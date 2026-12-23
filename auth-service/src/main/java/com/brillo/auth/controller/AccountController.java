package com.brillo.auth.controller;

import com.brillo.auth.security.CurrentUser;
import com.brillo.auth.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController {

    private final AuthService authService;

    public AccountController(AuthService authService) {
        this.authService = authService;
    }

    @DeleteMapping("/api/account")
    public ResponseEntity<Void> deleteAccount(Authentication authentication) {
        authService.deleteAccount(CurrentUser.userId(authentication));
        return ResponseEntity.noContent().build();
    }
}
