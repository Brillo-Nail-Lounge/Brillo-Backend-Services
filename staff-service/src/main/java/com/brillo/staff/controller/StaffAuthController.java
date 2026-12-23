package com.brillo.staff.controller;

import com.brillo.staff.dto.MeResponse;
import com.brillo.staff.dto.PasswordLoginRequest;
import com.brillo.staff.dto.PermissionsResponse;
import com.brillo.staff.dto.PinLoginRequest;
import com.brillo.staff.dto.PinLoginResponse;
import com.brillo.staff.dto.RefreshRequest;
import com.brillo.staff.dto.RevokeRequest;
import com.brillo.staff.dto.TokenResponse;
import com.brillo.staff.service.StaffAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/staff")
public class StaffAuthController {

    private final StaffAuthService authService;

    public StaffAuthController(StaffAuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/auth/login")
    public TokenResponse passwordLogin(
            @RequestBody(required = false) PasswordLoginRequest body,
            HttpServletRequest request) {
        return authService.loginPassword(body, request);
    }

    @PostMapping("/login")
    public PinLoginResponse pinLogin(
            @RequestBody(required = false) PinLoginRequest body,
            HttpServletRequest request) {
        return authService.loginPin(body, request);
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(
            @RequestBody(required = false) RefreshRequest body,
            HttpServletRequest request) {
        return authService.refresh(body, request);
    }

    @PostMapping("/revoke")
    public Map<String, Object> revoke(
            @RequestBody(required = false) RevokeRequest body,
            HttpServletRequest request) {
        return authService.revoke(body, request);
    }

    @PostMapping("/lock")
    public Map<String, Object> lock(HttpServletRequest request) {
        return authService.lock(request);
    }

    @GetMapping("/me")
    public MeResponse me(HttpServletRequest request) {
        return authService.me(request);
    }

    @GetMapping("/permissions")
    public PermissionsResponse permissions(HttpServletRequest request) {
        return authService.permissions(request);
    }
}
