package com.brillo.staff.service;

import com.brillo.staff.dto.AuditEntryDto;
import com.brillo.staff.entity.AuditLog;
import com.brillo.staff.entity.Device;
import com.brillo.staff.entity.StaffAccount;
import com.brillo.staff.exception.ApiException;
import com.brillo.staff.repository.AuditLogRepository;
import com.brillo.staff.repository.DeviceRepository;
import com.brillo.staff.repository.StaffAccountRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final StaffAccountRepository staffAccountRepository;
    private final DeviceRepository deviceRepository;
    private final ObjectMapper objectMapper;

    public AuditService(
            AuditLogRepository auditLogRepository,
            StaffAccountRepository staffAccountRepository,
            DeviceRepository deviceRepository,
            ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.staffAccountRepository = staffAccountRepository;
        this.deviceRepository = deviceRepository;
        this.objectMapper = objectMapper;
    }

    public void write(
            String staffId,
            String deviceId,
            String action,
            String entityType,
            String entityId,
            Map<String, Object> details,
            String ip,
            String userAgent) {

        AuditLog entry = AuditLog.builder()
                .id("aud_" + UUID.randomUUID())
                .staffAccountId(staffId)
                .deviceId(deviceId)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .details(serialize(details))
                .ipAddress(ip)
                .userAgent(userAgent == null || userAgent.isBlank()
                        ? null
                        : (userAgent.length() > 500 ? userAgent.substring(0, 500) : userAgent))
                .createdAt(Instant.now())
                .build();
        auditLogRepository.save(entry);
    }

    public List<AuditEntryDto> query(
            String action,
            String staffId,
            String deviceId,
            String entityType,
            String entityId,
            String fromRaw,
            String toRaw,
            String limitRaw) {

        List<Specification<AuditLog>> specs = new ArrayList<>();

        if (action != null && !action.isBlank()) {
            String prefix = action + "%";
            specs.add((root, query, cb) -> cb.like(root.get("action"), prefix));
        }
        if (staffId != null && !staffId.isBlank()) {
            specs.add((root, query, cb) -> cb.equal(root.get("staffAccountId"), staffId));
        }
        if (deviceId != null && !deviceId.isBlank()) {
            specs.add((root, query, cb) -> cb.equal(root.get("deviceId"), deviceId));
        }
        if (entityType != null && !entityType.isBlank()) {
            specs.add((root, query, cb) -> cb.equal(root.get("entityType"), entityType));
        }
        if (entityId != null && !entityId.isBlank()) {
            specs.add((root, query, cb) -> cb.equal(root.get("entityId"), entityId));
        }
        if (fromRaw != null && !fromRaw.isBlank()) {
            Instant from = parseInstant(fromRaw, "from");
            specs.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), from));
        }
        if (toRaw != null && !toRaw.isBlank()) {
            Instant to = parseInstant(toRaw, "to");
            specs.add((root, query, cb) -> cb.lessThanOrEqualTo(root.get("createdAt"), to));
        }

        int limit = parseLimit(limitRaw);
        Specification<AuditLog> spec = Specification.allOf(specs);
        List<AuditLog> rows = auditLogRepository.findAll(
                spec,
                PageRequest.of(
                        0,
                        limit,
                        Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))))
                .getContent();

        Map<String, String> staffNames = new LinkedHashMap<>();
        Map<String, String> deviceNames = new LinkedHashMap<>();

        List<AuditEntryDto> entries = new ArrayList<>();
        for (AuditLog row : rows) {
            String staffName = null;
            if (row.getStaffAccountId() != null) {
                staffName = staffNames.computeIfAbsent(row.getStaffAccountId(), id ->
                        staffAccountRepository.findById(id)
                                .map(StaffAccount::getName)
                                .orElse(null));
            }
            String deviceName = null;
            if (row.getDeviceId() != null) {
                deviceName = deviceNames.computeIfAbsent(row.getDeviceId(), id ->
                        deviceRepository.findById(id)
                                .map(Device::getName)
                                .orElse(null));
            }
            entries.add(new AuditEntryDto(
                    row.getId(),
                    row.getStaffAccountId(),
                    staffName,
                    row.getDeviceId(),
                    deviceName,
                    row.getAction(),
                    row.getEntityType(),
                    row.getEntityId(),
                    deserialize(row.getDetails()),
                    row.getIpAddress(),
                    row.getUserAgent(),
                    row.getCreatedAt()));
        }
        return entries;
    }

    private static int parseLimit(String limitRaw) {
        int limit = 50;
        if (limitRaw != null && !limitRaw.isBlank()) {
            try {
                double parsed = Double.parseDouble(limitRaw.trim());
                if (!Double.isNaN(parsed) && parsed != 0) {
                    limit = (int) Math.min(Math.max(parsed, 1), 200);
                }
            } catch (NumberFormatException ignored) {
                limit = 50;
            }
        }
        return limit;
    }

    private static Instant parseInstant(String raw, String field) {
        String value = raw.trim();
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException ignored) {
            // Try other ISO forms below.
        }
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException ignored) {
            // Try local date-time below.
        }
        try {
            return LocalDateTime.parse(value).atZone(ZoneId.systemDefault()).toInstant();
        } catch (DateTimeParseException ignored) {
            // Try date-only below.
        }
        try {
            return LocalDate.parse(value).atStartOfDay(ZoneId.systemDefault()).toInstant();
        } catch (DateTimeParseException ignored) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, field + " must be a valid ISO date.");
        }
    }

    private String serialize(Map<String, Object> details) {
        try {
            return objectMapper.writeValueAsString(details == null ? Map.of() : details);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize audit details.", ex);
        }
    }

    private Map<String, Object> deserialize(String details) {
        if (details == null || details.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(
                    details, new TypeReference<Map<String, Object>>() { });
            return parsed == null ? new LinkedHashMap<>() : parsed;
        } catch (JsonProcessingException ex) {
            return new LinkedHashMap<>();
        }
    }
}
