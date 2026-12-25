package com.brillo.auth.service;

import com.brillo.auth.entity.OAuthHandoff;
import com.brillo.auth.exception.ApiException;
import com.brillo.auth.oauth.SocialProvider;
import com.brillo.auth.repository.OAuthHandoffRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class OAuthHandoffService {

    static final Duration HANDOFF_TTL = Duration.ofMinutes(5);
    private static final int MAX_TOKEN_LENGTH = 4096;

    private final OAuthHandoffRepository handoffRepository;
    private final ObjectMapper objectMapper;

    public OAuthHandoffService(
            OAuthHandoffRepository handoffRepository,
            ObjectMapper objectMapper) {
        this.handoffRepository = handoffRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public String createAppleHandoff(String idToken, String userJson) {
        if (idToken == null || idToken.isBlank() || idToken.length() > MAX_TOKEN_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Missing Apple sign-in token.");
        }
        Instant now = Instant.now();
        handoffRepository.deleteByExpiresAtBefore(now);
        String code = "handoff_" + UUID.randomUUID();
        handoffRepository.save(OAuthHandoff.builder()
                .code(code)
                .provider(SocialProvider.APPLE.value())
                .idToken(idToken.trim())
                .name(extractName(userJson))
                .createdAt(now)
                .expiresAt(now.plus(HANDOFF_TTL))
                .build());
        return code;
    }

    /**
     * Consumes a handoff in its own transaction so the deletion commits even if
     * the caller's login transaction fails afterwards. A handoff code must never
     * become reusable after a failed login attempt.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AppleHandoff consumeAppleHandoff(String code) {
        if (code == null || code.isBlank()) {
            throw expiredHandoff();
        }
        OAuthHandoff handoff = handoffRepository.findByCode(code.trim())
                .orElseThrow(OAuthHandoffService::expiredHandoff);
        if (!SocialProvider.APPLE.value().equals(handoff.getProvider())
                || handoff.getExpiresAt() == null
                || !handoff.getExpiresAt().isAfter(Instant.now())) {
            handoffRepository.delete(handoff);
            throw expiredHandoff();
        }
        // Single-use: consuming removes the handoff in the same transaction.
        handoffRepository.delete(handoff);
        return new AppleHandoff(handoff.getIdToken(), handoff.getName());
    }

    private static ApiException expiredHandoff() {
        return new ApiException(
                HttpStatus.UNAUTHORIZED,
                "Apple sign-in expired. Please try again.");
    }

    private String extractName(String userJson) {
        if (userJson == null || userJson.isBlank()) {
            return null;
        }
        try {
            JsonNode name = objectMapper.readTree(userJson).path("name");
            String first = name.path("firstName").asText("").trim();
            String last = name.path("lastName").asText("").trim();
            String combined = (first + " " + last).trim();
            if (combined.isEmpty()) {
                return null;
            }
            return combined.length() > 120 ? combined.substring(0, 120) : combined;
        } catch (Exception ignored) {
            return null;
        }
    }

    public record AppleHandoff(String idToken, String name) {
    }
}
