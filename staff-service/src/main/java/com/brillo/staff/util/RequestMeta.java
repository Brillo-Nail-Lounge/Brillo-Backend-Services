package com.brillo.staff.util;

import jakarta.servlet.http.HttpServletRequest;

import java.util.regex.Pattern;

public final class RequestMeta {

    private static final Pattern IP_PATTERN = Pattern.compile("^[0-9a-fA-F:.]+$");

    private RequestMeta() {
    }

    public static String clientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String first = forwarded.split(",")[0].trim();
            if (IP_PATTERN.matcher(first).matches()) {
                return first;
            }
        }
        String remote = request.getRemoteAddr();
        if (remote != null && IP_PATTERN.matcher(remote).matches()) {
            return remote;
        }
        return null;
    }

    public static String userAgent(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String userAgent = request.getHeader("User-Agent");
        if (userAgent == null || userAgent.isBlank()) {
            return null;
        }
        return userAgent.length() > 500 ? userAgent.substring(0, 500) : userAgent;
    }
}
