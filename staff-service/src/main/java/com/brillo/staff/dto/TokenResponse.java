package com.brillo.staff.dto;

import java.time.Instant;

public record TokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        Instant refreshTokenExpiresAt,
        StaffSummary staff) {

    public static TokenResponse of(
            String accessToken,
            String refreshToken,
            long expiresIn,
            Instant refreshTokenExpiresAt,
            StaffSummary staff) {
        return new TokenResponse(
                accessToken,
                refreshToken,
                "Bearer",
                expiresIn,
                refreshTokenExpiresAt,
                staff);
    }
}
