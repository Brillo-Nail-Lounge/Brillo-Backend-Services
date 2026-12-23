package com.brillo.auth.service;

import com.brillo.auth.dto.LoginRequest;
import com.brillo.auth.dto.RegisterRequest;
import com.brillo.auth.entity.PointHistory;
import com.brillo.auth.entity.User;
import com.brillo.auth.exception.ApiException;
import com.brillo.auth.repository.PointHistoryRepository;
import com.brillo.auth.repository.UserRepository;
import com.brillo.auth.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PointHistoryRepository pointHistoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PointHistoryRepository pointHistoryRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.pointHistoryRepository = pointHistoryRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthSession register(RegisterRequest request) {
        String name = trim(request == null ? null : request.name());
        String email = normalizeEmail(request == null ? null : request.email());
        String password = request == null || request.password() == null ? "" : request.password();

        if (name.length() < 2) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please enter your full name.");
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please enter a valid email address.");
        }
        if (password.length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password must be at least 8 characters.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "An account with this email already exists.");
        }

        Instant now = Instant.now();
        User user = User.builder()
                .id("usr_" + UUID.randomUUID())
                .name(name)
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .loyaltyPoints(100)
                .referralCode(generateReferralCode(name))
                .createdAt(now)
                .build();
        userRepository.save(user);

        pointHistoryRepository.save(PointHistory.builder()
                .id("pts_" + UUID.randomUUID())
                .userId(user.getId())
                .label("Welcome bonus")
                .points(100)
                .createdAt(now)
                .build());

        return sessionFor(user);
    }

    @Transactional(readOnly = true)
    public AuthSession login(LoginRequest request) {
        String email = normalizeEmail(request == null ? null : request.email());
        String password = request == null || request.password() == null ? "" : request.password();

        if (email.isEmpty() || password.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email and password are required.");
        }

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "Invalid email or password."));

        if (user.getPasswordHash() == null
                || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }

        return sessionFor(user);
    }

    @Transactional(readOnly = true)
    public User requireUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Account not found."));
    }

    @Transactional
    public void deleteAccount(String userId) {
        if (!userRepository.existsById(userId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Account not found.");
        }
        pointHistoryRepository.deleteByUserId(userId);
        userRepository.deleteById(userId);
    }

    private AuthSession sessionFor(User user) {
        return new AuthSession(
                jwtService.createCustomerToken(user.getId(), user.getEmail(), user.getName()),
                user);
    }

    private String generateReferralCode(String name) {
        String prefix = name.trim().split("\\s+")[0]
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]", "");
        if (prefix.isEmpty()) {
            prefix = "BRILLO";
        }
        if (prefix.length() > 8) {
            prefix = prefix.substring(0, 8);
        }

        String code;
        do {
            code = prefix + String.format("%04X", RANDOM.nextInt(0x10000));
        } while (userRepository.existsByReferralCode(code));
        return code;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String normalizeEmail(String value) {
        return trim(value).toLowerCase(Locale.ROOT);
    }

    public record AuthSession(String token, User user) {
    }
}
