package com.brillo.auth.oauth;

import com.brillo.auth.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SocialTokenVerifierTests {

    private static final JwtDecoder FAILING_DECODER = token -> {
        throw new JwtException("invalid");
    };

    @Test
    void googleVerifierExtractsIdentityAndChecksNonce() {
        JwtDecoder decoder = token -> jwt(
                "google-sub",
                Map.of(
                        "email", "anna@example.com",
                        "email_verified", true,
                        "name", "Anna Sharma",
                        "nonce", "raw-nonce"));
        GoogleTokenVerifier verifier = new GoogleTokenVerifier(decoder, List.of("google-client"));

        SocialIdentity identity = verifier.verify("token", "raw-nonce");

        assertEquals("google-sub", identity.subject());
        assertEquals("anna@example.com", identity.email());
        assertTrue(identity.emailVerified());
        assertEquals("Anna Sharma", identity.name());
    }

    @Test
    void googleVerifierRejectsMismatchedNonceAndUnconfiguredClientIds() {
        JwtDecoder decoder = token -> jwt(
                "google-sub",
                Map.of("email", "anna@example.com", "email_verified", "true", "nonce", "other-nonce"));
        GoogleTokenVerifier verifier = new GoogleTokenVerifier(decoder, List.of("google-client"));

        ApiException nonceError = assertThrows(
                ApiException.class,
                () -> verifier.verify("token", "raw-nonce"));
        assertEquals(HttpStatus.UNAUTHORIZED, nonceError.getStatus());

        GoogleTokenVerifier unconfigured = new GoogleTokenVerifier(FAILING_DECODER, List.of());
        ApiException configError = assertThrows(
                ApiException.class,
                () -> unconfigured.verify("token", null));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, configError.getStatus());
    }

    @Test
    void appleVerifierHashesRawNonceBeforeComparingAndParsesStringVerification() {
        String expectedHashedNonce = OAuthJwtSupport.sha256Hex("raw-nonce");
        JwtDecoder decoder = token -> jwt(
                "apple-sub",
                Map.of(
                        "email", "relay@privaterelay.appleid.com",
                        "email_verified", "true",
                        "nonce", expectedHashedNonce));
        AppleTokenVerifier verifier = new AppleTokenVerifier(decoder, List.of("com.brillo.ios"));

        SocialIdentity identity = verifier.verify("token", "raw-nonce");

        assertEquals("apple-sub", identity.subject());
        assertEquals("relay@privaterelay.appleid.com", identity.email());
        assertTrue(identity.emailVerified());

        ApiException nonceError = assertThrows(
                ApiException.class,
                () -> verifier.verify("token", "wrong-nonce"));
        assertEquals(HttpStatus.UNAUTHORIZED, nonceError.getStatus());
    }

    @Test
    void verifierRejectsInvalidTokenAndMissingSubject() {
        GoogleTokenVerifier invalid = new GoogleTokenVerifier(FAILING_DECODER, List.of("google-client"));
        ApiException decodeError = assertThrows(
                ApiException.class,
                () -> invalid.verify("token", null));
        assertEquals(HttpStatus.UNAUTHORIZED, decodeError.getStatus());

        JwtDecoder missingSubject = token -> jwt(null, Map.of("email", "anna@example.com"));
        AppleTokenVerifier missingAppleSubject =
                new AppleTokenVerifier(missingSubject, List.of("com.brillo.ios"));
        ApiException subjectError = assertThrows(
                ApiException.class,
                () -> missingAppleSubject.verify("token", null));
        assertEquals(HttpStatus.UNAUTHORIZED, subjectError.getStatus());
    }

    @Test
    void jwtSupportParsesAudiencesAndBooleanClaims() {
        assertEquals(List.of("a", "b"), OAuthJwtSupport.parseClientIds(" a, b,, a "));
        assertTrue(OAuthJwtSupport.isTrueClaim(true));
        assertTrue(OAuthJwtSupport.isTrueClaim("TRUE"));
        assertFalse(OAuthJwtSupport.isTrueClaim(false));
        assertFalse(OAuthJwtSupport.isTrueClaim(null));
        assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                OAuthJwtSupport.sha256Hex("abc"));
    }

    private static Jwt jwt(String subject, Map<String, Object> claims) {
        Jwt.Builder builder = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300));
        if (subject != null) {
            builder.subject(subject);
        }
        claims.forEach(builder::claim);
        return builder.build();
    }
}
