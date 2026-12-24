package com.brillo.staff.service;

import com.brillo.staff.entity.StaffAccount;
import com.brillo.staff.entity.StaffSession;
import com.brillo.staff.exception.ApiException;
import com.brillo.staff.repository.StaffAccountRepository;
import com.brillo.staff.repository.StaffSessionRepository;
import com.brillo.staff.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class StaffTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JwtService jwtService;
    private final StaffSessionRepository sessionRepository;
    private final StaffAccountRepository accountRepository;
    private final long refreshTtlSeconds;

    public StaffTokenService(
            JwtService jwtService,
            StaffSessionRepository sessionRepository,
            StaffAccountRepository accountRepository,
            @Value("${brillo.staff.refresh-ttl-seconds:43200}") long refreshTtlSeconds) {
        this.jwtService = jwtService;
        this.sessionRepository = sessionRepository;
        this.accountRepository = accountRepository;
        this.refreshTtlSeconds = refreshTtlSeconds;
    }

    public static String randomToken(int bytes) {
        byte[] buffer = new byte[bytes];
        RANDOM.nextBytes(buffer);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer);
    }

    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(String.valueOf(value).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable.", ex);
        }
    }

    @Transactional
    public SessionTokens createSession(
            StaffAccount staff,
            String deviceId,
            String ip,
            String userAgent) {

        Instant now = Instant.now();
        String sessionId = "ses_" + UUID.randomUUID();
        String refreshToken = randomToken(32);
        Instant expiresAt = now.plusSeconds(refreshTtlSeconds);

        StaffSession session = StaffSession.builder()
                .id(sessionId)
                .staffAccountId(staff.getId())
                .deviceId(deviceId)
                .refreshTokenHash(sha256(refreshToken))
                .ipAddress(ip)
                .userAgent(truncate(userAgent, 500))
                .createdAt(now)
                .expiresAt(expiresAt)
                .build();
        sessionRepository.save(session);

        String accessToken = jwtService.createStaffToken(
                staff.getId(),
                staff.getEmail(),
                staff.getRole(),
                sessionId,
                deviceId);

        return new SessionTokens(
                sessionId,
                refreshToken,
                accessToken,
                jwtService.accessTtlSeconds(),
                expiresAt,
                deviceId);
    }

    /**
     * Rotates a refresh token. Replaying an already rotated token revokes every
     * active session for that staff member; the revocation must survive the
     * rejected request, hence noRollbackFor.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public RotatedSession rotateSession(String refreshToken, String ip, String userAgent) {
        String token = refreshToken == null ? "" : refreshToken.trim();
        if (token.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "refreshToken is required.");
        }

        Instant now = Instant.now();
        StaffSession session = sessionRepository
                .findByRefreshTokenHashForUpdate(sha256(token))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "Invalid refresh token."));

        if (session.getRevokedAt() != null) {
            if ("ROTATED".equals(session.getRevokedReason())) {
                sessionRepository.revokeAllForReuse(session.getStaffAccountId(), now);
            }
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED, "Session has been revoked. Please sign in again.");
        }

        if (session.getExpiresAt() == null || !session.getExpiresAt().isAfter(now)) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED, "Session expired. Please sign in again.");
        }

        StaffAccount staff = accountRepository.findById(session.getStaffAccountId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "Invalid refresh token."));
        if (!Boolean.TRUE.equals(staff.getActive())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Staff account is disabled.");
        }

        session.setRevokedAt(now);
        session.setRevokedBy(staff.getId());
        session.setRevokedReason("ROTATED");
        session.setLastUsedAt(now);
        sessionRepository.save(session);

        SessionTokens tokens = createSession(
                staff, session.getDeviceId(), ip, userAgent);
        return new RotatedSession(staff, session.getDeviceId(), tokens);
    }

    @Transactional
    public int revokeSession(String sessionId, String revokedBy, String reason) {
        return sessionRepository.revokeSession(sessionId, revokedBy, reason, Instant.now());
    }

    @Transactional
    public int revokeStaffSessions(String staffId, String revokedBy, String reason) {
        return sessionRepository.revokeAllForStaff(staffId, revokedBy, reason, Instant.now());
    }

    @Transactional
    public int revokeDeviceSessions(String deviceId, String revokedBy, String reason) {
        return sessionRepository.revokeAllForDevice(deviceId, revokedBy, reason, Instant.now());
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() > max ? value.substring(0, max) : value;
    }

    public record SessionTokens(
            String sessionId,
            String refreshToken,
            String accessToken,
            long accessTokenExpiresIn,
            Instant refreshTokenExpiresAt,
            String deviceId) {
    }

    public record RotatedSession(
            StaffAccount staff,
            String deviceId,
            SessionTokens tokens) {
    }
}
