package com.brillo.staff.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Instant;
import java.util.Date;
import java.util.Arrays;

@Service
public class JwtService {

    public static final String JWT_ISSUER = "brillo-api";
    public static final String STAFF_AUDIENCE = "brillo-staff";
    public static final String STAFF_TOKEN_TYPE = "staff";

    private final Key key;
    private final long accessTtlSeconds;

    public JwtService(
            @Value("${brillo.jwt.secret:brillo-local-dev-jwt-secret-change-me}") String secret,
            @Value("${brillo.staff.access-ttl-seconds:900}") long accessTtlSeconds) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("brillo.jwt.secret must be at least 32 bytes");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.accessTtlSeconds = accessTtlSeconds;
    }

    public long accessTtlSeconds() {
        return accessTtlSeconds;
    }

    public String createStaffToken(
            String staffId,
            String email,
            String role,
            String sessionId,
            String deviceId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(staffId)
                .claim("email", email)
                .claim("role", role)
                .claim("typ", STAFF_TOKEN_TYPE)
                .claim("sid", sessionId)
                .claim("dev", deviceId)
                .setIssuer(JWT_ISSUER)
                .setAudience(STAFF_AUDIENCE)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(accessTtlSeconds)))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * Parses a staff access token. Customer tokens are rejected because they
     * lack the staff audience/issuer and typ=staff claim.
     */
    public StaffClaims parseStaffToken(String token) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();

        if (!JWT_ISSUER.equals(claims.getIssuer())) {
            throw new JwtException("Invalid token issuer");
        }
        String audience = claims.getAudience();
        boolean audienceMatches = audience != null
                && Arrays.stream(audience.split(","))
                        .map(String::trim)
                        .anyMatch(STAFF_AUDIENCE::equals);
        if (!audienceMatches) {
            throw new JwtException("Invalid token audience");
        }
        if (!STAFF_TOKEN_TYPE.equals(claims.get("typ", String.class))) {
            throw new JwtException("Not a staff token");
        }
        String sessionId = claims.get("sid", String.class);
        String role = claims.get("role", String.class);
        if (claims.getSubject() == null
                || claims.getSubject().isBlank()
                || sessionId == null
                || sessionId.isBlank()
                || role == null
                || role.isBlank()) {
            throw new JwtException("Incomplete staff token");
        }

        return new StaffClaims(
                claims.getSubject(),
                claims.get("email", String.class),
                role,
                sessionId,
                claims.get("dev", String.class));
    }

    public record StaffClaims(
            String staffId,
            String email,
            String role,
            String sessionId,
            String deviceId) {
    }
}
