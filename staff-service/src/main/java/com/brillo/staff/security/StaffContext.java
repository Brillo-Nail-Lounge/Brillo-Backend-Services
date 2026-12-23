package com.brillo.staff.security;

public record StaffContext(
        String staffId,
        String staffName,
        String staffEmail,
        String staffRole,
        String sessionId,
        String deviceId) {
}
