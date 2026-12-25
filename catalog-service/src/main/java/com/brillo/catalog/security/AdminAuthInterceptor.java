package com.brillo.catalog.security;

import com.brillo.catalog.exception.AdminApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AdminAuthInterceptor implements HandlerInterceptor {

    private final StaffAuthorizationClient authorizationClient;

    public AdminAuthInterceptor(StaffAuthorizationClient authorizationClient) {
        this.authorizationClient = authorizationClient;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ") || header.substring(7).isBlank()) {
            throw new AdminApiException(HttpStatus.UNAUTHORIZED, "Staff authentication required.");
        }
        AdminActor actor = authorizationClient.authorize(header);
        request.setAttribute(AdminActor.ATTRIBUTE, actor);
        return true;
    }
}
