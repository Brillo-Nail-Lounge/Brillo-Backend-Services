package com.brillo.staff.service;

import com.brillo.staff.dto.ActivateDeviceRequest;
import com.brillo.staff.dto.ActivationResponse;
import com.brillo.staff.dto.DeviceDto;
import com.brillo.staff.dto.DeviceSecretRequest;
import com.brillo.staff.dto.DeviceStaffMember;
import com.brillo.staff.dto.DeviceStaffResponse;
import com.brillo.staff.dto.DeviceSummary;
import com.brillo.staff.dto.EnrollDeviceRequest;
import com.brillo.staff.dto.EnrollmentResponse;
import com.brillo.staff.entity.Device;
import com.brillo.staff.entity.StaffAccount;
import com.brillo.staff.exception.ApiException;
import com.brillo.staff.repository.DeviceRepository;
import com.brillo.staff.repository.StaffAccountRepository;
import com.brillo.staff.repository.StaffPinRepository;
import com.brillo.staff.security.StaffContext;
import com.brillo.staff.util.Details;
import com.brillo.staff.util.RequestMeta;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class DeviceService {

    private static final List<String> DEVICE_TYPES =
            List.of("ANDROID_TABLET", "IPAD", "WEB");

    private final DeviceRepository deviceRepository;
    private final StaffAccountRepository accountRepository;
    private final StaffPinRepository pinRepository;
    private final StaffTokenService tokenService;
    private final AuditService auditService;
    private final SseService sseService;
    private final long enrollmentTtlSeconds;

    public DeviceService(
            DeviceRepository deviceRepository,
            StaffAccountRepository accountRepository,
            StaffPinRepository pinRepository,
            StaffTokenService tokenService,
            AuditService auditService,
            SseService sseService,
            @Value("${brillo.staff.enrollment-ttl-seconds:900}") long enrollmentTtlSeconds) {
        this.deviceRepository = deviceRepository;
        this.accountRepository = accountRepository;
        this.pinRepository = pinRepository;
        this.tokenService = tokenService;
        this.auditService = auditService;
        this.sseService = sseService;
        this.enrollmentTtlSeconds = enrollmentTtlSeconds;
    }

    public Device authenticateDevice(String deviceId, String deviceSecret) {
        if (deviceId == null || deviceId.isBlank()
                || deviceSecret == null || deviceSecret.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED, "Device credentials are required.");
        }
        Device device = deviceRepository.findById(deviceId.trim()).orElse(null);
        if (device == null
                || "REVOKED".equals(device.getStatus())
                || device.getDeviceSecretHash() == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Device is not enrolled.");
        }
        if (!device.getDeviceSecretHash().equals(StaffTokenService.sha256(deviceSecret))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid device credentials.");
        }
        return device;
    }

    public EnrollmentResponse enroll(
            EnrollDeviceRequest body,
            StaffContext actor,
            HttpServletRequest request) {

        String name = body == null || body.name() == null ? "" : body.name().trim();
        String type = body == null || body.type() == null
                ? ""
                : body.type().trim().toUpperCase(Locale.ROOT);

        if (name.isEmpty() || name.length() > 80) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Device name is required (max 80 characters).");
        }
        if (!DEVICE_TYPES.contains(type)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Device type must be one of: " + String.join(", ", DEVICE_TYPES) + ".");
        }

        Instant now = Instant.now();
        String enrollmentToken = StaffTokenService.randomToken(24);
        Instant expiresAt = now.plusSeconds(enrollmentTtlSeconds);
        String id = "dev_" + UUID.randomUUID();

        Device device = Device.builder()
                .id(id)
                .name(name)
                .type(type)
                .enrollmentTokenHash(StaffTokenService.sha256(enrollmentToken))
                .enrollmentTokenExpiry(expiresAt)
                .status("PENDING")
                .createdAt(now)
                .updatedAt(now)
                .build();
        deviceRepository.save(device);

        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);
        auditService.write(
                actor.staffId(),
                null,
                "device.enrollment_created",
                "device",
                id,
                Details.of("name", name, "type", type),
                ip,
                userAgent);
        sseService.broadcast(
                "device.enrolled",
                Details.of("deviceId", id, "name", name, "type", type));

        return new EnrollmentResponse(DeviceDto.from(device), enrollmentToken, expiresAt);
    }

    public ActivationResponse activate(
            ActivateDeviceRequest body,
            HttpServletRequest request) {

        String enrollmentToken = body == null || body.enrollmentToken() == null
                ? ""
                : body.enrollmentToken().trim();
        if (enrollmentToken.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "enrollmentToken is required.");
        }

        Instant now = Instant.now();
        Device device = deviceRepository
                .findByEnrollmentTokenHashAndStatus(
                        StaffTokenService.sha256(enrollmentToken), "PENDING")
                .orElse(null);
        if (device == null
                || device.getEnrollmentTokenExpiry() == null
                || !device.getEnrollmentTokenExpiry().isAfter(now)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "Enrollment token is invalid or expired.");
        }

        String deviceSecret = StaffTokenService.randomToken(32);
        device.setDeviceSecretHash(StaffTokenService.sha256(deviceSecret));
        device.setStatus("ENROLLED");
        device.setActivatedAt(now);
        device.setLastSeenAt(now);
        device.setEnrollmentTokenHash(null);
        device.setEnrollmentTokenExpiry(null);
        device.setUpdatedAt(now);
        deviceRepository.save(device);

        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);
        auditService.write(
                null,
                device.getId(),
                "device.activated",
                "device",
                device.getId(),
                Details.of("name", device.getName(), "type", device.getType()),
                ip,
                userAgent);
        sseService.broadcast(
                "device.activated",
                Details.of("deviceId", device.getId(), "name", device.getName()));

        return new ActivationResponse(DeviceDto.from(device), deviceSecret);
    }

    public DeviceStaffResponse staffForDevice(
            String deviceId,
            DeviceSecretRequest body,
            HttpServletRequest request) {

        Device device = authenticateDevice(
                deviceId, body == null ? null : body.deviceSecret());

        Instant now = Instant.now();
        device.setLastSeenAt(now);
        device.setUpdatedAt(now);
        deviceRepository.save(device);

        List<DeviceStaffMember> staff = accountRepository
                .findByActiveTrueOrderByNameAsc()
                .stream()
                .map(account -> new DeviceStaffMember(
                        account.getId(),
                        account.getName(),
                        account.getRole(),
                        pinRepository.hasActivePin(account.getId(), now)))
                .toList();

        return new DeviceStaffResponse(
                new DeviceSummary(device.getId(), device.getName(), device.getType()),
                staff);
    }

    public List<DeviceDto> listDevices() {
        return deviceRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(DeviceDto::from)
                .toList();
    }

    public Map<String, Object> revokeDevice(
            String deviceId,
            StaffContext actor,
            HttpServletRequest request) {

        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "Device not found."));

        Instant now = Instant.now();
        device.setStatus("REVOKED");
        device.setDeviceSecretHash(null);
        device.setEnrollmentTokenHash(null);
        device.setEnrollmentTokenExpiry(null);
        device.setCurrentStaffId(null);
        device.setRevokedAt(now);
        device.setUpdatedAt(now);
        deviceRepository.save(device);

        int revokedSessions = tokenService.revokeDeviceSessions(
                deviceId, actor.staffId(), "DEVICE_REVOKED");

        String ip = RequestMeta.clientIp(request);
        String userAgent = RequestMeta.userAgent(request);
        auditService.write(
                actor.staffId(),
                actor.deviceId(),
                "device.revoked",
                "device",
                deviceId,
                Details.of("revokedSessions", revokedSessions),
                ip,
                userAgent);
        sseService.broadcast(
                "device.revoked", Details.of("deviceId", deviceId));

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("device", DeviceDto.from(device));
        response.put("revokedSessions", revokedSessions);
        return response;
    }
}
