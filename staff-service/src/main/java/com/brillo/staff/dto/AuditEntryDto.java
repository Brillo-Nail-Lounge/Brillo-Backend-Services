package com.brillo.staff.dto;

import java.time.Instant;
import java.util.Map;

public record AuditEntryDto(
        String id,
        String staffId,
        String staffName,
        String deviceId,
        String deviceName,
        String action,
        String entityType,
        String entityId,
        Map<String, Object> details,
        String ipAddress,
        String userAgent,
        Instant createdAt) {
}
