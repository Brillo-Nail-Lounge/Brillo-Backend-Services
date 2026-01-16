package com.brillo.auth.controller;

import com.brillo.auth.dto.AuthRequest;
import com.brillo.auth.entity.User;
import com.brillo.auth.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private UserRepository userRepository;

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody AuthRequest request) {
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            return ResponseEntity.badRequest().body("Email already exists");
        }
        User user = User.builder()
                .email(request.getEmail())
                .password(request.getPassword()) // NOTE: Hash this in production
                .name(request.getName())
                .role("USER")
                .build();
        userRepository.save(user);
        return ResponseEntity.ok("User registered successfully");
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody AuthRequest request) {
        Optional<User> userOpt = userRepository.findByEmail(request.getEmail());
        if (userOpt.isPresent() && userOpt.get().getPassword().equals(request.getPassword())) {
            // Generate mock token
            Map<String, String> token = new HashMap<>();
            token.put("token", "mock-jwt-token-for-" + userOpt.get().getId());
            token.put("userId", String.valueOf(userOpt.get().getId()));
            token.put("name", userOpt.get().getName());
            return ResponseEntity.ok(token);
        }
        return ResponseEntity.status(401).body("Invalid credentials");
    }

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(@RequestHeader(value = "Authorization", required = false) String token) {
        // Mock validation
        if (token == null || !token.startsWith("Bearer mock-jwt-token-")) {
            return ResponseEntity.status(401).body("Unauthorized");
        }
        // In real app, parse token. Here we mock returning the admin user or first user
        // found.
        return ResponseEntity.ok(userRepository.findAll().stream().findFirst().orElse(null));
    }
}
