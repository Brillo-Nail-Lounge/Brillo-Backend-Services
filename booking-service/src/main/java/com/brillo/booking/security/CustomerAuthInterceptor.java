package com.brillo.booking.security;

import com.brillo.booking.exception.ApiException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class CustomerAuthInterceptor implements HandlerInterceptor {

    private final JwtService jwtService;

    public CustomerAuthInterceptor(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler) {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in to continue.");
        }

        String token = header.substring("Bearer ".length()).trim();
        try {
            JwtService.CustomerClaims claims = jwtService.parseCustomerToken(token);
            request.setAttribute(
                    CurrentCustomer.ATTRIBUTE,
                    new CurrentCustomer(
                            claims.userId(), claims.email(), claims.name()));
            return true;
        } catch (JwtException | IllegalArgumentException ex) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED, "Session expired. Please sign in again.");
        }
    }
}
