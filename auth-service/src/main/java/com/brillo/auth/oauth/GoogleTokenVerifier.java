package com.brillo.auth.oauth;

import com.brillo.auth.exception.ApiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class GoogleTokenVerifier implements SocialTokenVerifier {

    public static final String PROVIDER = "google";
    private static final String ISSUER = "https://accounts.google.com";

    private final JwtDecoder decoder;
    private final List<String> allowedClientIds;

    @Autowired
    public GoogleTokenVerifier(
            @Value("${brillo.oauth.google.client-ids:}") String clientIds,
            @Value("${brillo.oauth.google.jwks-uri:https://www.googleapis.com/oauth2/v3/certs}")
            String jwksUri) {
        this(OAuthJwtSupport.decoder(
                        jwksUri,
                        ISSUER,
                        OAuthJwtSupport.parseClientIds(clientIds)),
                OAuthJwtSupport.parseClientIds(clientIds));
    }

    GoogleTokenVerifier(JwtDecoder decoder, List<String> allowedClientIds) {
        this.decoder = decoder;
        this.allowedClientIds = allowedClientIds;
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public SocialIdentity verify(String idToken, String nonce) {
        if (idToken == null || idToken.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Missing Google sign-in token.");
        }
        if (allowedClientIds.isEmpty()) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Google sign-in is not configured yet.");
        }

        Jwt jwt;
        try {
            jwt = decoder.decode(idToken.trim());
        } catch (JwtException ex) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Google sign-in could not be verified. Please try again.");
        }

        if (nonce != null && !nonce.isBlank()) {
            String tokenNonce = jwt.getClaimAsString("nonce");
            if (!OAuthJwtSupport.constantTimeEquals(nonce.trim(), tokenNonce)) {
                throw new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "Google sign-in could not be verified. Please try again.");
            }
        }

        String subject = jwt.getSubject();
        if (subject == null || subject.isBlank()) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Google sign-in could not be verified. Please try again.");
        }

        String name = jwt.getClaimAsString("name");
        if (name == null || name.isBlank()) {
            String givenName = jwt.getClaimAsString("given_name");
            String familyName = jwt.getClaimAsString("family_name");
            name = ((givenName == null ? "" : givenName) + " "
                    + (familyName == null ? "" : familyName)).trim();
        }

        return new SocialIdentity(
                subject,
                jwt.getClaimAsString("email"),
                OAuthJwtSupport.isTrueClaim(jwt.getClaim("email_verified")),
                name);
    }
}
