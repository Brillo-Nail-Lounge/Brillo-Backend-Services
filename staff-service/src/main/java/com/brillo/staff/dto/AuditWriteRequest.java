package com.brillo.staff.dto;

import java.util.Map;

public record AuditWriteRequest(
        String action,
        String entityType,
        String entityId,
        Map<String, Object> details) {
}
