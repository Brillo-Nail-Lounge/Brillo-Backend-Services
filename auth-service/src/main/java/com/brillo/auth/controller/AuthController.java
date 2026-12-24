package com.brillo.auth.controller;

import com.brillo.auth.dto.AuthResponse;
import com.brillo.auth.dto.AuthUserDto;
import com.brillo.auth.dto.LoginRequest;
import com.brillo.auth.dto.MeResponse;
import com.brillo.auth.dto.RegisterRequest;
import com.brillo.auth.entity.User;
import com.brillo.auth.security.CurrentUser;
import com.brillo.auth.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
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
