package com.brillo.staff.dto;

import java.time.Instant;

public record PinLoginResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        Instant refreshTokenExpiresAt,
        StaffSummary staff,
        DeviceDto device) {
}
