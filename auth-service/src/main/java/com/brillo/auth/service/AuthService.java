package com.brillo.auth.service;

import com.brillo.auth.dto.LoginRequest;
import com.brillo.auth.dto.OAuthLoginRequest;
import com.brillo.auth.dto.RegisterRequest;
import com.brillo.auth.entity.OAuthAccount;
import com.brillo.auth.entity.PointHistory;
import com.brillo.auth.entity.User;
import com.brillo.auth.exception.ApiException;
import com.brillo.auth.oauth.SocialIdentity;
import com.brillo.auth.oauth.SocialProvider;
import com.brillo.auth.oauth.SocialTokenVerifier;
import com.brillo.auth.repository.OAuthAccountRepository;
import com.brillo.auth.repository.PointHistoryRepository;
import com.brillo.auth.repository.UserRepository;
import com.brillo.auth.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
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
    private final OAuthAccountRepository oauthAccountRepository;
    private final OAuthHandoffService oauthHandoffService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final List<SocialTokenVerifier> socialTokenVerifiers;

    public AuthService(
            UserRepository userRepository,
            PointHistoryRepository pointHistoryRepository,
            OAuthAccountRepository oauthAccountRepository,
            OAuthHandoffService oauthHandoffService,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            List<SocialTokenVerifier> socialTokenVerifiers) {
        this.userRepository = userRepository;
        this.pointHistoryRepository = pointHistoryRepository;
        this.oauthAccountRepository = oauthAccountRepository;
        this.oauthHandoffService = oauthHandoffService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.socialTokenVerifiers = socialTokenVerifiers;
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

        User user = createCustomer(name, email, passwordEncoder.encode(password));
        return sessionFor(user);
    }

    @Transactional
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

    @Transactional
    public AuthSession loginWithSocial(String providerValue, OAuthLoginRequest request) {
        SocialProvider provider = SocialProvider.fromPath(providerValue);
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Missing sign-in details.");
        }

        String idToken = request.idToken();
        String nonce = request.nonce();
        String name = request.name();
        if (provider == SocialProvider.APPLE
                && request.handoffCode() != null
                && !request.handoffCode().isBlank()) {
            if (nonce == null || nonce.isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Missing sign-in nonce.");
            }
            OAuthHandoffService.AppleHandoff handoff =
                    oauthHandoffService.consumeAppleHandoff(request.handoffCode());
            idToken = handoff.idToken();
            if (name == null || name.isBlank()) {
                name = handoff.name();
            }
        }
        if (idToken == null || idToken.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Missing sign-in token.");
        }

        SocialTokenVerifier verifier = socialTokenVerifiers.stream()
                .filter(candidate -> provider.value().equals(candidate.provider()))
                .findFirst()
                .orElseThrow(() -> new ApiException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        provider.label() + " sign-in is not configured yet."));

        SocialIdentity identity = verifier.verify(idToken, nonce);
        String providerLabel = provider.label();

        OAuthAccount linkedAccount = oauthAccountRepository
                .findByProviderAndSubject(provider.value(), identity.subject())
                .orElse(null);
        if (linkedAccount != null) {
            User linkedUser = userRepository.findById(linkedAccount.getUserId())
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.UNAUTHORIZED,
                            "We couldn't find the account linked to this " + providerLabel + " login."));
            return sessionFor(linkedUser);
        }

        String email = normalizeEmail(identity.email());
        if (email.isEmpty() || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "We couldn't get an email address from your " + providerLabel + " account.");
        }
        if (!identity.emailVerified()) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Your " + providerLabel + " email address isn't verified.");
        }

        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null) {
            String displayName = resolveDisplayName(name, identity.name(), providerLabel);
            user = createCustomer(displayName, email, null);
        }

        oauthAccountRepository.save(OAuthAccount.builder()
                .id("oauth_" + UUID.randomUUID())
                .userId(user.getId())
                .provider(provider.value())
                .subject(identity.subject())
                .email(email)
                .createdAt(Instant.now())
                .build());
        return sessionFor(user);
    }

    @Transactional
    public String createAppleWebHandoff(String idToken, String userJson) {
        return oauthHandoffService.createAppleHandoff(idToken, userJson);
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
        oauthAccountRepository.deleteByUserId(userId);
        userRepository.deleteById(userId);
    }

    private User createCustomer(String name, String email, String passwordHash) {
        Instant now = Instant.now();
        User user = User.builder()
                .id("usr_" + UUID.randomUUID())
                .name(name)
                .email(email)
                .passwordHash(passwordHash)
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
        return user;
    }

    private AuthSession sessionFor(User user) {
        return new AuthSession(
                jwtService.createCustomerToken(user.getId(), user.getEmail(), user.getName()),
                user);
    }

    private static String resolveDisplayName(
            String requestedName, String providerName, String providerLabel) {
        String candidate = trim(requestedName);
        if (candidate.length() < 2) {
            candidate = trim(providerName);
        }
        if (candidate.length() >= 2) {
            return candidate.length() > 120 ? candidate.substring(0, 120) : candidate;
        }
        return providerLabel + " Member";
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
