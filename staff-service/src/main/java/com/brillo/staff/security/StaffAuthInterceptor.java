package com.brillo.staff.security;

import com.brillo.staff.entity.Device;
import com.brillo.staff.entity.StaffAccount;
import com.brillo.staff.entity.StaffSession;
import com.brillo.staff.exception.ApiException;
import com.brillo.staff.repository.DeviceRepository;
import com.brillo.staff.repository.StaffAccountRepository;
import com.brillo.staff.repository.StaffSessionRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Instant;
import java.util.Optional;

@Component
public class StaffAuthInterceptor implements HandlerInterceptor {

    private final JwtService jwtService;
    private final StaffSessionRepository sessionRepository;
    private final StaffAccountRepository accountRepository;
    private final DeviceRepository deviceRepository;

    public StaffAuthInterceptor(
            JwtService jwtService,
            StaffSessionRepository sessionRepository,
            StaffAccountRepository accountRepository,
            DeviceRepository deviceRepository) {
        this.jwtService = jwtService;
        this.sessionRepository = sessionRepository;
        this.accountRepository = accountRepository;
        this.deviceRepository = deviceRepository;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler) {

        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        StaffContext context = authenticate(request);

        RequirePermission required = handlerMethod.getMethodAnnotation(RequirePermission.class);
        if (required == null) {
            required = handlerMethod.getBeanType().getAnnotation(RequirePermission.class);
        }
        if (required != null && !Permissions.can(context.staffRole(), required.value())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Your role (" + context.staffRole() + ") cannot perform this action.");
        }

        request.setAttribute(CurrentStaff.ATTRIBUTE, context);
        return true;
    }

    /**
     * Authenticates a staff access token from the Authorization header or the
     * access_token query parameter (used by EventSource clients).
     */
    public StaffContext authenticate(HttpServletRequest request) {
        String token = bearerToken(request);
        if (token == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Staff authentication required.");
        }

        JwtService.StaffClaims claims;
        try {
            claims = jwtService.parseStaffToken(token);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED, "Staff session expired or invalid.");
        }

        StaffSession session = sessionRepository.findById(claims.sessionId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "Staff session has been revoked."));
        if (session.getRevokedAt() != null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Staff session has been revoked.");
        }
        Instant now = Instant.now();
        if (session.getExpiresAt() == null || !session.getExpiresAt().isAfter(now)) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED, "Staff session expired. Please sign in again.");
        }

        StaffAccount account = accountRepository.findById(session.getStaffAccountId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "Staff session has been revoked."));
        if (!Boolean.TRUE.equals(account.getActive())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Staff account is disabled.");
        }
        if (!claims.staffId().equals(account.getId())
                || !claims.role().equals(account.getRole())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Staff session is no longer valid.");
        }

        if (session.getDeviceId() != null) {
            Optional<Device> device = deviceRepository.findById(session.getDeviceId());
            device.ifPresent(d -> {
                d.setLastSeenAt(now);
                if (!"REVOKED".equals(d.getStatus())) {
                    d.setStatus("ONLINE");
                }
                d.setUpdatedAt(now);
                deviceRepository.save(d);
            });
        }

        return new StaffContext(
                account.getId(),
                account.getName(),
                account.getEmail(),
                account.getRole(),
                session.getId(),
                session.getDeviceId());
    }

    private static String bearerToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring("Bearer ".length()).trim();
            if (!token.isEmpty()) {
                return token;
            }
        }
        String queryToken = request.getParameter("access_token");
        if (queryToken != null && !queryToken.isBlank()) {
            return queryToken.trim();
        }
        return null;
    }
}
