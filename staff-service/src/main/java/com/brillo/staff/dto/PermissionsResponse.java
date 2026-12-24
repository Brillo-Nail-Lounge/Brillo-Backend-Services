package com.brillo.staff.dto;

import java.util.List;
import java.util.Map;

public record PermissionsResponse(
        String role,
        List<String> permissions,
        Map<String, List<String>> matrix) {
}
