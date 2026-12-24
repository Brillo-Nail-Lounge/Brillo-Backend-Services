package com.brillo.staff.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record CreatedDiscountDto(
        String id,
        String bookingId,
        BigDecimal amount,
        String reason,
        String appliedBy,
        Instant createdAt) {
}
