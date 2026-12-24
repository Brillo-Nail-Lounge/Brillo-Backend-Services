package com.brillo.staff.dto;

public record RevokeRequest(String refreshToken, Boolean all, String staffId) {
}
