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
public class AppleTokenVerifier implements SocialTokenVerifier {

    public static final String PROVIDER = "apple";
    private static final String ISSUER = "https://appleid.apple.com";

    private final JwtDecoder decoder;
    private final List<String> allowedClientIds;

    @Autowired
    public AppleTokenVerifier(
            @Value("${brillo.oauth.apple.client-ids:}") String clientIds,
            @Value("${brillo.oauth.apple.jwks-uri:https://appleid.apple.com/auth/keys}")
            String jwksUri) {
        this(OAuthJwtSupport.decoder(
                        jwksUri,
                        ISSUER,
                        OAuthJwtSupport.parseClientIds(clientIds)),
                OAuthJwtSupport.parseClientIds(clientIds));
    }

    AppleTokenVerifier(JwtDecoder decoder, List<String> allowedClientIds) {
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
            throw new ApiException(HttpStatus.BAD_REQUEST, "Missing Apple sign-in token.");
        }
        if (allowedClientIds.isEmpty()) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Apple sign-in is not configured yet.");
        }

        Jwt jwt;
        try {
            jwt = decoder.decode(idToken.trim());
        } catch (JwtException ex) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Apple sign-in could not be verified. Please try again.");
        }

        if (nonce != null && !nonce.isBlank()) {
            String tokenNonce = jwt.getClaimAsString("nonce");
            String expected = OAuthJwtSupport.sha256Hex(nonce.trim());
            if (!OAuthJwtSupport.constantTimeEquals(expected, tokenNonce)) {
                throw new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "Apple sign-in could not be verified. Please try again.");
            }
        }

        String subject = jwt.getSubject();
        if (subject == null || subject.isBlank()) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Apple sign-in could not be verified. Please try again.");
        }

        return new SocialIdentity(
                subject,
                jwt.getClaimAsString("email"),
                OAuthJwtSupport.isTrueClaim(jwt.getClaim("email_verified")),
                jwt.getClaimAsString("name"));
    }
}
