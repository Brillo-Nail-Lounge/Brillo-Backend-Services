package com.brillo.staff.service;

import com.brillo.staff.dto.CreateStaffAccountRequest;
import com.brillo.staff.dto.SetPinRequest;
import com.brillo.staff.dto.StaffDirectoryEntryDto;
import com.brillo.staff.dto.StaffDto;
import com.brillo.staff.dto.StaffListDto;
import com.brillo.staff.dto.UpdateStaffAccountRequest;
import com.brillo.staff.entity.StaffAccount;
import com.brillo.staff.entity.StaffPin;
import com.brillo.staff.exception.ApiException;
import com.brillo.staff.repository.StaffAccountRepository;
import com.brillo.staff.repository.StaffPinRepository;
import com.brillo.staff.security.Permissions;
import com.brillo.staff.security.StaffContext;
import com.brillo.staff.util.Details;
import com.brillo.staff.util.RequestMeta;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class StaffAccountService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PIN_PATTERN = Pattern.compile("^\\d{4,6}$");

    private final StaffAccountRepository accountRepository;
    private final StaffPinRepository pinRepository;
    private final StaffTokenService tokenService;
    private final BCryptPasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public StaffAccountService(
            StaffAccountRepository accountRepository,
            StaffPinRepository pinRepository,
            StaffTokenService tokenService,
            BCryptPasswordEncoder passwordEncoder,
            AuditService auditService) {
        this.accountRepository = accountRepository;
        this.pinRepository = pinRepository;
        this.tokenService = tokenService;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    public List<StaffListDto> listAccounts() {
        Instant now = Instant.now();
        return accountRepository.findAllByOrderByCreatedAtAscIdAsc()
                .stream()
                .map(account -> StaffListDto.from(
                        account, pinRepository.hasActivePin(account.getId(), now)))
                .toList();
    }

    /**
     * Active staff available for booking assignment. Readable by every role
     * with queue access so front desk can assign without staff-management
     * permissions.
     */
    public List<StaffDirectoryEntryDto> listDirectory() {
        return accountRepository.findAllByOrderByCreatedAtAscIdAsc()
                .stream()
                .filter(account -> Boolean.TRUE.equals(account.getActive()))
                .map(StaffDirectoryEntryDto::from)
                .toList();
    }

    @Transactional
    public StaffDto createAccount(
            CreateStaffAccountRequest body,
            StaffContext actor,
            HttpServletRequest request) {

        String name = body == null || body.name() == null ? "" : body.name().trim();
        String email = body == null || body.email() == null
                ? ""
                : body.email().trim().toLowerCase(Locale.ROOT);
        String password = body == null || body.password() == null ? "" : body.password();
        String role = body == null || body.role() == null
                ? ""
                : body.role().trim().toUpperCase(Locale.ROOT);
        String pin = body == null || body.pin() == null ? null : body.pin().trim();

        if (name.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Name is required.");
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A valid email is required.");
        }
        if (password.length() < 8) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "Password must be at least 8 characters.");
        }
        if (!Permissions.ROLES.contains(role)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Role must be one of: " + String.join(", ", Permissions.ROLES) + ".");
        }
        if ("OWNER".equals(role) && !"OWNER".equals(actor.staffRole())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN, "Only an OWNER can create another OWNER.");
        }
        if (pin != null && !PIN_PATTERN.matcher(pin).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PIN must be 4-6 digits.");
        }
        if (accountRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "A staff account with that email already exists.");
        }

        Instant now = Instant.now();
        String id = "stf_" + UUID.randomUUID();
        StaffAccount account = StaffAccount.builder()
                .id(id)
                .name(name)
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .role(role)
                .active(true)
                .createdAt(now)
                .failedLoginAttempts(0)
                .build();
        account = accountRepository.save(account);

        if (pin != null) {
            pinRepository.save(StaffPin.builder()
                    .id("pin_" + UUID.randomUUID())
                    .staffAccountId(id)
                    .pinHash(passwordEncoder.encode(pin))
                    .createdAt(now)
                    .revoked(false)
                    .build());
        }

        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);
        auditService.write(
                actor.staffId(),
                actor.deviceId(),
                "staff.account_created",
                "staff_account",
                id,
                Details.of("email", email, "role", role, "hasPin", pin != null),
                ip,
                userAgent);
        if (pin != null) {
            auditService.write(
                    actor.staffId(),
                    actor.deviceId(),
                    "staff.pin_set",
                    "staff_account",
                    id,
                    Details.of(),
                    ip,
                    userAgent);
        }

        return StaffDto.from(account);
    }

    @Transactional
    public StaffDto updateAccount(
            String targetId,
            UpdateStaffAccountRequest body,
            StaffContext actor,
            HttpServletRequest request) {

        StaffAccount target = accountRepository.findById(targetId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "Staff account not found."));

        String newName = null;
        String newRole = null;
        Boolean newActive = null;

        if (body != null) {
            if (body.name() != null) {
                String name = body.name().trim();
                if (name.isEmpty()) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Name cannot be empty.");
                }
                newName = name;
            }
            if (body.role() != null) {
                String role = body.role().trim().toUpperCase(Locale.ROOT);
                if (!Permissions.ROLES.contains(role)) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "Role must be one of: " + String.join(", ", Permissions.ROLES) + ".");
                }
                newRole = role;
            }
            if (body.isActive() != null) {
                newActive = body.isActive();
            }
        }

        if (target.getId().equals(actor.staffId())) {
            if (newRole != null && !newRole.equals(target.getRole())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST, "You cannot change your own role.");
            }
            if (Boolean.FALSE.equals(newActive)) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST, "You cannot deactivate your own account.");
            }
        }
        if (!"OWNER".equals(actor.staffRole())) {
            if ("OWNER".equals(target.getRole())) {
                throw new ApiException(
                        HttpStatus.FORBIDDEN, "Only an OWNER can modify an OWNER account.");
            }
            if ("OWNER".equals(newRole)) {
                throw new ApiException(
                        HttpStatus.FORBIDDEN, "Only an OWNER can grant the OWNER role.");
            }
        }

        Map<String, Object> changes = new LinkedHashMap<>();
        if (newName != null) {
            changes.put("name", newName);
        }
        if (newRole != null) {
            changes.put("role", newRole);
        }
        if (newActive != null) {
            changes.put("is_active", newActive);
        }
        if (changes.isEmpty()) {
            return StaffDto.from(target);
        }

        String originalRole = target.getRole();
        if (newName != null) {
            target.setName(newName);
        }
        if (newRole != null) {
            target.setRole(newRole);
        }
        if (newActive != null) {
            target.setActive(newActive);
        }
        StaffAccount updated = accountRepository.save(target);

        boolean roleChanged = newRole != null && !newRole.equals(originalRole);
        boolean deactivated = Boolean.FALSE.equals(newActive);
        if (roleChanged || deactivated) {
            tokenService.revokeStaffSessions(
                    target.getId(), actor.staffId(), "ACCOUNT_CHANGED");
        }

        auditService.write(
                actor.staffId(),
                actor.deviceId(),
                "staff.account_updated",
                "staff_account",
                target.getId(),
                Details.of("changes", changes),
                RequestMeta.clientIp(request),
                RequestMeta.userAgent(request));

        return StaffDto.from(updated);
    }

    @Transactional
    public Map<String, Object> setPin(
            String targetId,
            SetPinRequest body,
            StaffContext actor,
            HttpServletRequest request) {

        String pin = body == null || body.pin() == null ? "" : body.pin().trim();
        if (!PIN_PATTERN.matcher(pin).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PIN must be 4-6 digits.");
        }

        StaffAccount target = accountRepository.findById(targetId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "Staff account not found."));

        boolean isSelf = target.getId().equals(actor.staffId());
        boolean canManage = Permissions.can(actor.staffRole(), Permissions.STAFF_MANAGE);
        if (!canManage && !isSelf) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Your role cannot change another staff member's PIN.");
        }
        if (!isSelf && "OWNER".equals(target.getRole())
                && !"OWNER".equals(actor.staffRole())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN, "Only an OWNER can change an OWNER PIN.");
        }
        if (!canManage && isSelf) {
            String currentPassword = body == null || body.currentPassword() == null
                    ? ""
                    : body.currentPassword();
            boolean valid = !currentPassword.isEmpty()
                    && passwordEncoder.matches(currentPassword, target.getPasswordHash());
            if (!valid) {
                throw new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "currentPassword is required to change your own PIN.");
            }
        }

        Instant now = Instant.now();
        pinRepository.revokeActivePins(target.getId(), actor.staffId(), now);
        pinRepository.save(StaffPin.builder()
                .id("pin_" + UUID.randomUUID())
                .staffAccountId(target.getId())
                .pinHash(passwordEncoder.encode(pin))
                .createdAt(now)
                .revoked(false)
                .build());

        auditService.write(
                actor.staffId(),
                actor.deviceId(),
                "staff.pin_set",
                "staff_account",
                target.getId(),
                Details.of(),
                RequestMeta.clientIp(request),
                RequestMeta.userAgent(request));

        return Map.of("ok", true);
    }

    @Transactional
    public Map<String, Object> revokePin(
            String targetId,
            StaffContext actor,
            HttpServletRequest request) {

        StaffAccount target = accountRepository.findById(targetId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "Staff account not found."));

        boolean isSelf = target.getId().equals(actor.staffId());
        boolean canManage = Permissions.can(actor.staffRole(), Permissions.STAFF_MANAGE);
        if (!canManage && !isSelf) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Your role cannot revoke another staff member's PIN.");
        }
        if (!isSelf && "OWNER".equals(target.getRole())
                && !"OWNER".equals(actor.staffRole())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN, "Only an OWNER can revoke an OWNER PIN.");
        }

        int revokedPins = pinRepository.revokeActivePins(
                target.getId(), actor.staffId(), Instant.now());
        auditService.write(
                actor.staffId(),
                actor.deviceId(),
                "staff.pin_revoked",
                "staff_account",
                target.getId(),
                Details.of("revokedPins", revokedPins),
                RequestMeta.clientIp(request),
                RequestMeta.userAgent(request));

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("ok", true);
        response.put("revokedPins", revokedPins);
        return response;
    }
}
