package com.brillo.auth.dto;

public record AuthResponse(String token, AuthUserDto user) {
}
