package com.brillo.staff.dto;

import java.util.List;

public record MeResponse(StaffDto staff, String deviceId, List<String> permissions) {
}
