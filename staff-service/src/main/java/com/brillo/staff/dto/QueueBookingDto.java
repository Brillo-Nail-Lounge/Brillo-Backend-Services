package com.brillo.staff.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record QueueBookingDto(
        String id,
        String customerId,
        String customerName,
        String customerEmail,
        String serviceId,
        String serviceName,
        String stylistName,
        String date,
        String time,
        String status,
        String customerStatus,
        String assignedStaffId,
        String assignedStaffName,
        BigDecimal price,
        BigDecimal discount,
        BigDecimal total,
        BigDecimal paid,
        BigDecimal balance,
        Instant checkedInAt,
        Instant startedAt,
        Instant completedAt,
        Instant createdAt) {
}
