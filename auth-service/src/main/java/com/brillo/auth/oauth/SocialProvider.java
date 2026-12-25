package com.brillo.auth.oauth;

import com.brillo.auth.exception.ApiException;
import org.springframework.http.HttpStatus;

import java.util.Locale;

public enum SocialProvider {
    GOOGLE("google", "Google"),
    APPLE("apple", "Apple");

    private final String value;
    private final String label;

    SocialProvider(String value, String label) {
        this.value = value;
        this.label = label;
    }

    public String value() {
        return value;
    }

    public String label() {
        return label;
    }

    public static SocialProvider fromPath(String value) {
        if (value != null) {
            String normalized = value.trim().toLowerCase(Locale.ROOT);
            for (SocialProvider provider : values()) {
                if (provider.value.equals(normalized)) {
                    return provider;
                }
            }
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported sign-in provider.");
    }
}
