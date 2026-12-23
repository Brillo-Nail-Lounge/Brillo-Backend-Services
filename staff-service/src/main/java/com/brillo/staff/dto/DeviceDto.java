package com.brillo.staff.dto;

import com.brillo.staff.entity.Device;

import java.time.Instant;

public record DeviceDto(
        String id,
        String name,
        String type,
        String status,
        String currentStaffId,
        Instant lastSeenAt,
        Instant activatedAt,
        Instant revokedAt,
        Instant createdAt,
        Instant enrollmentExpiresAt) {

    public static DeviceDto from(Device device) {
        return new DeviceDto(
                device.getId(),
                device.getName(),
                device.getType(),
                device.getStatus(),
                device.getCurrentStaffId(),
                device.getLastSeenAt(),
                device.getActivatedAt(),
                device.getRevokedAt(),
                device.getCreatedAt(),
                device.getEnrollmentTokenExpiry());
    }
}
