package com.brillo.staff.service;

import com.brillo.staff.dto.DeviceDto;
import com.brillo.staff.dto.MeResponse;
import com.brillo.staff.dto.PermissionsResponse;
import com.brillo.staff.dto.PinLoginRequest;
import com.brillo.staff.dto.PinLoginResponse;
import com.brillo.staff.dto.PasswordLoginRequest;
import com.brillo.staff.dto.RefreshRequest;
import com.brillo.staff.dto.RevokeRequest;
import com.brillo.staff.dto.StaffDto;
import com.brillo.staff.dto.StaffSummary;
import com.brillo.staff.dto.TokenResponse;
import com.brillo.staff.entity.Device;
import com.brillo.staff.entity.StaffAccount;
import com.brillo.staff.entity.StaffPin;
import com.brillo.staff.entity.StaffSession;
import com.brillo.staff.exception.ApiException;
import com.brillo.staff.repository.DeviceRepository;
import com.brillo.staff.repository.StaffAccountRepository;
import com.brillo.staff.repository.StaffPinRepository;
import com.brillo.staff.repository.StaffSessionRepository;
import com.brillo.staff.security.CurrentStaff;
import com.brillo.staff.security.Permissions;
import com.brillo.staff.security.StaffAuthInterceptor;
import com.brillo.staff.security.StaffContext;
import com.brillo.staff.util.Details;
import com.brillo.staff.util.RequestMeta;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class StaffAuthService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PIN_PATTERN = Pattern.compile("^\\d{4,6}$");

    private final StaffAccountRepository accountRepository;
    private final StaffPinRepository pinRepository;
    private final StaffSessionRepository sessionRepository;
    private final DeviceRepository deviceRepository;
    private final StaffTokenService tokenService;
    private final DeviceService deviceService;
    private final StaffAuthInterceptor authInterceptor;
    private final BCryptPasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final SseService sseService;
    private final int maxFailedAttempts;
    private final int lockMinutes;

    public StaffAuthService(
            StaffAccountRepository accountRepository,
            StaffPinRepository pinRepository,
            StaffSessionRepository sessionRepository,
            DeviceRepository deviceRepository,
            StaffTokenService tokenService,
            DeviceService deviceService,
            StaffAuthInterceptor authInterceptor,
            BCryptPasswordEncoder passwordEncoder,
            AuditService auditService,
            SseService sseService,
            @Value("${brillo.staff.max-failed-attempts:5}") int maxFailedAttempts,
            @Value("${brillo.staff.lock-minutes:5}") int lockMinutes) {
        this.accountRepository = accountRepository;
        this.pinRepository = pinRepository;
        this.sessionRepository = sessionRepository;
        this.deviceRepository = deviceRepository;
        this.tokenService = tokenService;
        this.deviceService = deviceService;
        this.authInterceptor = authInterceptor;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.sseService = sseService;
        this.maxFailedAttempts = maxFailedAttempts;
        this.lockMinutes = lockMinutes;
    }

    public TokenResponse loginPassword(PasswordLoginRequest body, HttpServletRequest request) {
        String email = body == null || body.email() == null
                ? ""
                : body.email().trim().toLowerCase(Locale.ROOT);
        String password = body == null || body.password() == null ? "" : body.password();
        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);

        if (!EMAIL_PATTERN.matcher(email).matches() || password.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "Email and password are required.");
        }

        StaffAccount staff = accountRepository.findByEmailIgnoreCase(email).orElse(null);
        if (staff == null) {
            recordFailedAttempt(
                    null, "staff.login_failed", email, null, ip, userAgent);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }

        if (!Boolean.TRUE.equals(staff.getActive())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Staff account is disabled.");
        }

        checkLocked(staff);
        clearExpiredLock(staff);

        if (!passwordEncoder.matches(password, staff.getPasswordHash())) {
            FailedAttempt failure = recordFailedAttempt(
                    staff, "staff.login_failed", email, null, ip, userAgent);
            if (failure.locked()) {
                throw lockedException(failure.lockedUntil(), (long) lockMinutes * 60);
            }
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password.",
                    Details.of("remainingAttempts",
                            Math.max(maxFailedAttempts - failure.attempts(), 0)));
        }

        staff.setFailedLoginAttempts(0);
        staff.setLockedUntil(null);
        staff.setLastLoginAt(Instant.now());
        staff = accountRepository.save(staff);

        StaffTokenService.SessionTokens session =
                tokenService.createSession(staff, null, ip, userAgent);
        auditService.write(
                staff.getId(),
                null,
                "staff.login",
                "staff_account",
                staff.getId(),
                Details.of("method", "password"),
                ip,
                userAgent);

        return TokenResponse.of(
                session.accessToken(),
                session.refreshToken(),
                session.accessTokenExpiresIn(),
                session.refreshTokenExpiresAt(),
                StaffSummary.from(staff));
    }

    public PinLoginResponse loginPin(PinLoginRequest body, HttpServletRequest request) {
        String deviceId = body == null || body.deviceId() == null ? "" : body.deviceId().trim();
        String deviceSecret = body == null || body.deviceSecret() == null
                ? ""
                : body.deviceSecret();
        String staffId = body == null || body.staffId() == null ? "" : body.staffId().trim();
        String pin = body == null || body.pin() == null ? "" : body.pin().trim();
        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);

        Device device = deviceService.authenticateDevice(deviceId, deviceSecret);

        if (staffId.isEmpty() || !PIN_PATTERN.matcher(pin).matches()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "staffId and a 4-6 digit PIN are required.");
        }

        Instant now = Instant.now();
        StaffAccount staff = accountRepository.findById(staffId).orElse(null);
        StaffPin activePin = null;
        if (staff != null) {
            List<StaffPin> pins = pinRepository.findActivePins(staffId, now);
            activePin = pins.isEmpty() ? null : pins.get(0);
        }
        if (staff == null || activePin == null) {
            recordFailedAttempt(
                    null, "staff.pin_login_failed", null, device.getId(), ip, userAgent);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid staff or PIN.");
        }

        if (!Boolean.TRUE.equals(staff.getActive())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Staff account is disabled.");
        }

        checkLocked(staff);
        clearExpiredLock(staff);

        if (!passwordEncoder.matches(pin, activePin.getPinHash())) {
            FailedAttempt failure = recordFailedAttempt(
                    staff, "staff.pin_login_failed", staff.getEmail(), device.getId(), ip, userAgent);
            if (failure.locked()) {
                throw lockedException(failure.lockedUntil(), (long) lockMinutes * 60);
            }
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid staff or PIN.",
                    Details.of("remainingAttempts",
                            Math.max(maxFailedAttempts - failure.attempts(), 0)));
        }

        staff.setFailedLoginAttempts(0);
        staff.setLockedUntil(null);
        staff.setLastLoginAt(now);
        staff = accountRepository.save(staff);

        device.setCurrentStaffId(staff.getId());
        device.setStatus("ONLINE");
        device.setLastSeenAt(now);
        device.setUpdatedAt(now);
        device = deviceRepository.save(device);

        StaffTokenService.SessionTokens session =
                tokenService.createSession(staff, device.getId(), ip, userAgent);
        auditService.write(
                staff.getId(),
                device.getId(),
                "staff.pin_login",
                "staff_account",
                staff.getId(),
                Details.of("method", "pin"),
                ip,
                userAgent);

        return new PinLoginResponse(
                session.accessToken(),
                session.refreshToken(),
                "Bearer",
                session.accessTokenExpiresIn(),
                session.refreshTokenExpiresAt(),
                StaffSummary.from(staff),
                DeviceDto.from(device));
    }

    public TokenResponse refresh(RefreshRequest body, HttpServletRequest request) {
        String refreshToken = body == null || body.refreshToken() == null
                ? ""
                : body.refreshToken().trim();
        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);

        StaffTokenService.RotatedSession rotated =
                tokenService.rotateSession(refreshToken, ip, userAgent);
        StaffTokenService.SessionTokens session = rotated.tokens();

        auditService.write(
                rotated.staff().getId(),
                rotated.deviceId(),
                "staff.token_refreshed",
                "staff_session",
                session.sessionId(),
                Details.of(),
                ip,
                userAgent);

        return TokenResponse.of(
                session.accessToken(),
                session.refreshToken(),
                session.accessTokenExpiresIn(),
                session.refreshTokenExpiresAt(),
                StaffSummary.from(rotated.staff()));
    }

    public Map<String, Object> revoke(RevokeRequest body, HttpServletRequest request) {
        String refreshToken = body == null || body.refreshToken() == null
                ? ""
                : body.refreshToken().trim();
        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);

        if (!refreshToken.isEmpty()) {
            StaffSession session = sessionRepository
                    .findByRefreshTokenHash(StaffTokenService.sha256(refreshToken))
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.UNAUTHORIZED, "Invalid refresh token."));
            tokenService.revokeSession(
                    session.getId(), session.getStaffAccountId(), "REVOKED");
            auditService.write(
                    session.getStaffAccountId(),
                    session.getDeviceId(),
                    "staff.session_revoked",
                    "staff_session",
                    session.getId(),
                    Details.of("via", "refresh_token"),
                    ip,
                    userAgent);
            return Map.of("ok", true);
        }

        StaffContext context = authInterceptor.authenticate(request);

        if (body != null && Boolean.TRUE.equals(body.all())) {
            String requestedStaffId = body.staffId() == null ? "" : body.staffId().trim();
            String targetStaffId = requestedStaffId.isEmpty()
                    ? context.staffId()
                    : requestedStaffId;
            if (!targetStaffId.equals(context.staffId())
                    && !Permissions.can(context.staffRole(), Permissions.STAFF_MANAGE)) {
                throw new ApiException(
                        HttpStatus.FORBIDDEN,
                        "Your role cannot revoke another staff member's sessions.");
            }
            int count = tokenService.revokeStaffSessions(
                    targetStaffId, context.staffId(), "REVOKED_ALL");
            auditService.write(
                    context.staffId(),
                    context.deviceId(),
                    "staff.sessions_revoked",
                    "staff_account",
                    targetStaffId,
                    Details.of("count", count, "all", true),
                    ip,
                    userAgent);
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("ok", true);
            response.put("revokedSessions", count);
            return response;
        }

        tokenService.revokeSession(context.sessionId(), context.staffId(), "REVOKED");
        auditService.write(
                context.staffId(),
                context.deviceId(),
                "staff.session_revoked",
                "staff_session",
                context.sessionId(),
                Details.of("via", "access_token"),
                ip,
                userAgent);
        return Map.of("ok", true);
    }

    public Map<String, Object> lock(HttpServletRequest request) {
        StaffContext context = CurrentStaff.from(request);
        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);

        tokenService.revokeSession(context.sessionId(), context.staffId(), "AUTO_LOCK");

        if (context.deviceId() != null) {
            deviceRepository.findById(context.deviceId()).ifPresent(device -> {
                Instant now = Instant.now();
                device.setCurrentStaffId(null);
                device.setStatus("OFFLINE");
                device.setLastSeenAt(now);
                device.setUpdatedAt(now);
                deviceRepository.save(device);
            });
        }

        auditService.write(
                context.staffId(),
                context.deviceId(),
                "staff.locked",
                "staff_session",
                context.sessionId(),
                Details.of("reason", "AUTO_LOCK"),
                ip,
                userAgent);
        sseService.broadcast(
                "device.locked",
                Details.of("deviceId", context.deviceId(), "staffId", context.staffId()));

        return Map.of("ok", true);
    }

    public MeResponse me(HttpServletRequest request) {
        StaffContext context = CurrentStaff.from(request);
        StaffAccount account = accountRepository.findById(context.staffId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "Staff account not found."));
        return new MeResponse(
                StaffDto.from(account),
                context.deviceId(),
                Permissions.forRole(context.staffRole()));
    }

    public PermissionsResponse permissions(HttpServletRequest request) {
        StaffContext context = CurrentStaff.from(request);
        return new PermissionsResponse(
                context.staffRole(),
                Permissions.forRole(context.staffRole()),
                Permissions.ROLE_PERMISSIONS);
    }

    private void checkLocked(StaffAccount staff) {
        if (staff.getLockedUntil() != null
                && staff.getLockedUntil().isAfter(Instant.now())) {
            long retryAfterSeconds = Math.max(
                    (long) Math.ceil(
                            (staff.getLockedUntil().toEpochMilli() - System.currentTimeMillis()) / 1000.0),
                    1);
            throw lockedException(staff.getLockedUntil(), retryAfterSeconds);
        }
    }

    private ApiException lockedException(Instant lockedUntil, long retryAfterSeconds) {
        return new ApiException(
                HttpStatus.valueOf(423),
                "Account temporarily locked due to failed attempts.",
                Details.of(
                        "retryAfterSeconds", retryAfterSeconds,
                        "lockedUntil", lockedUntil));
    }

    private void clearExpiredLock(StaffAccount staff) {
        if (staff.getLockedUntil() != null
                && !staff.getLockedUntil().isAfter(Instant.now())) {
            staff.setFailedLoginAttempts(0);
            staff.setLockedUntil(null);
            accountRepository.save(staff);
        }
    }

    private FailedAttempt recordFailedAttempt(
            StaffAccount staff,
            String action,
            String email,
            String deviceId,
            String ip,
            String userAgent) {

        Integer attempts = null;
        Instant lockedUntil = null;
        if (staff != null) {
            int current = staff.getFailedLoginAttempts() == null
                    ? 0
                    : staff.getFailedLoginAttempts();
            int updated = current + 1;
            if (updated >= maxFailedAttempts) {
                lockedUntil = Instant.now().plusSeconds((long) lockMinutes * 60);
                staff.setLockedUntil(lockedUntil);
            }
            staff.setFailedLoginAttempts(updated);
            accountRepository.save(staff);
            attempts = updated;
        }

        auditService.write(
                staff == null ? null : staff.getId(),
                deviceId,
                action,
                "staff_account",
                staff == null ? null : staff.getId(),
                Details.of(
                        "email", email != null ? email : (staff == null ? null : staff.getEmail()),
                        "attempts", attempts),
                ip,
                userAgent);

        boolean locked = lockedUntil != null && lockedUntil.isAfter(Instant.now());
        return new FailedAttempt(attempts, locked, lockedUntil);
    }

    private record FailedAttempt(Integer attempts, boolean locked, Instant lockedUntil) {
    }
}
