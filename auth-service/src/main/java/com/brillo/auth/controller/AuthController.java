package com.brillo.auth.controller;

import com.brillo.auth.dto.AuthResponse;
import com.brillo.auth.dto.AuthUserDto;
import com.brillo.auth.dto.LoginRequest;
import com.brillo.auth.dto.MeResponse;
import com.brillo.auth.dto.OAuthLoginRequest;
import com.brillo.auth.dto.RegisterRequest;
import com.brillo.auth.entity.User;
import com.brillo.auth.exception.ApiException;
import com.brillo.auth.security.CurrentUser;
import com.brillo.auth.service.AuthService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final String appleAppCallbackUri;

    public AuthController(
            AuthService authService,
            @Value("${brillo.oauth.apple.app-callback-uri:com.naillounge.brillocolor://oauth/apple/callback}")
            String appleAppCallbackUri) {
        this.authService = authService;
        this.appleAppCallbackUri = appleAppCallbackUri;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@RequestBody(required = false) RegisterRequest request) {
        AuthService.AuthSession session = authService.register(request);
        return new AuthResponse(session.token(), AuthUserDto.from(session.user()));
    }

    @PostMapping("/login")
    public AuthResponse login(@RequestBody(required = false) LoginRequest request) {
        AuthService.AuthSession session = authService.login(request);
        return new AuthResponse(session.token(), AuthUserDto.from(session.user()));
    }

    @PostMapping("/oauth/{provider}")
    public AuthResponse loginWithSocial(
            @PathVariable String provider,
            @RequestBody(required = false) OAuthLoginRequest request) {
        AuthService.AuthSession session = authService.loginWithSocial(provider, request);
        return new AuthResponse(session.token(), AuthUserDto.from(session.user()));
    }

    /**
     * Apple posts the web authorization result here (form_post) for flows that
     * cannot use the native iOS SDK, such as Android. The identity token is
     * exchanged for a short-lived, single-use handoff code that redirects back
     * to the app; the raw nonce stays in the app and is required to redeem it.
     */
    @PostMapping(
            value = "/oauth/apple/callback",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<Void> appleWebCallback(
            @RequestParam MultiValueMap<String, String> params) {
        String state = params.getFirst("state");
        String error = params.getFirst("error");
        String idToken = params.getFirst("id_token");

        if (error != null && !error.isBlank()) {
            return appleRedirect(Map.of("error", error), state);
        }
        if (idToken == null || idToken.isBlank()) {
            return appleRedirect(Map.of("error", "invalid_request"), state);
        }
        try {
            String code = authService.createAppleWebHandoff(idToken, params.getFirst("user"));
            return appleRedirect(Map.of("code", code), state);
        } catch (ApiException ex) {
            return appleRedirect(Map.of("error", "invalid_request"), state);
        }
    }

    private ResponseEntity<Void> appleRedirect(Map<String, String> query, String state) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(appleAppCallbackUri);
        query.forEach(builder::queryParam);
        if (state != null && !state.isBlank()) {
            builder.queryParam("state", state);
        }
        URI location = builder.build().encode().toUri();
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(location).build();
    }

    @PostMapping("/logout")
    public Map<String, Object> logout() {
        return Map.of("ok", true);
    }

    @GetMapping("/me")
    public MeResponse me(Authentication authentication) {
        User user = authService.requireUser(CurrentUser.userId(authentication));
        return new MeResponse(AuthUserDto.from(user));
    }
}
