package com.brillo.auth.dto;

public record OAuthLoginRequest(
        String idToken,
        String nonce,
        String name,
        String handoffCode) {
}
