package com.brillo.booking;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

final class TestTokens {

    private static final String SECRET = "brillo-test-secret-key-0123456789abcdef";

    private TestTokens() {
    }

    static String customer(String userId) {
        return token(userId, "customer");
    }

    static String staff() {
        return token("stf_admin", "staff");
    }

    private static String token(String subject, String type) {
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(subject)
                .claim("email", subject + "@example.com")
                .claim("name", "Anna")
                .claim("typ", type)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(3600)))
                .signWith(
                        Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)),
                        SignatureAlgorithm.HS256)
                .compact();
    }
}
