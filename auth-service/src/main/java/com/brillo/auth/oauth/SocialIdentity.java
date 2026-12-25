package com.brillo.auth.oauth;

public record SocialIdentity(
        String subject,
        String email,
        boolean emailVerified,
        String name) {
}
