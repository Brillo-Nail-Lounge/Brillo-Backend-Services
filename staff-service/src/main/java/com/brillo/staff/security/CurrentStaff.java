package com.brillo.staff.security;

import com.brillo.staff.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;

public final class CurrentStaff {

    public static final String ATTRIBUTE = StaffContext.class.getName();

    private CurrentStaff() {
    }

    public static StaffContext from(HttpServletRequest request) {
        Object value = request.getAttribute(ATTRIBUTE);
        if (value instanceof StaffContext context) {
            return context;
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "Staff authentication required.");
    }
}
