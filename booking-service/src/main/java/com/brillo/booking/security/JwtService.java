package com.brillo.booking.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Key;

@Service
public class JwtService {

    public static final String CUSTOMER_TOKEN_TYPE = "customer";

    private final Key key;

    public JwtService(
            @Value("${brillo.jwt.secret:brillo-local-dev-jwt-secret-change-me}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("brillo.jwt.secret must be at least 32 bytes");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public CustomerClaims parseCustomerToken(String token) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();

        if (!CUSTOMER_TOKEN_TYPE.equals(claims.get("typ", String.class))) {
            throw new JwtException("Not a customer token");
        }
        if (claims.getSubject() == null || claims.getSubject().isBlank()) {
            throw new JwtException("Missing token subject");
        }
        return new CustomerClaims(
                claims.getSubject(),
                claims.get("email", String.class),
                claims.get("name", String.class));
    }

    public record CustomerClaims(String userId, String email, String name) {
    }
}
