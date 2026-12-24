package com.brillo.staff.dto;

import java.time.Instant;

public record EnrollmentResponse(DeviceDto device, String enrollmentToken, Instant expiresAt) {
}
