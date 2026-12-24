package com.brillo.booking.security;

import com.brillo.booking.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;

public record CurrentCustomer(String userId, String email, String name) {

    public static final String ATTRIBUTE = CurrentCustomer.class.getName();

    public static CurrentCustomer from(HttpServletRequest request) {
        Object value = request.getAttribute(ATTRIBUTE);
        if (value instanceof CurrentCustomer customer) {
            return customer;
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in to continue.");
    }
}
