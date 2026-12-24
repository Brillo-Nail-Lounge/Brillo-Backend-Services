package com.brillo.auth.security;

import com.brillo.auth.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;

public final class CurrentUser {

    private CurrentUser() {
    }

    public static String userId(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof JwtService.CustomerClaims claims)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in to continue.");
        }
        return claims.userId();
    }
}
