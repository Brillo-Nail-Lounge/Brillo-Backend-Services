package com.brillo.staff.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record DiscountDto(
        String id,
        BigDecimal amount,
        String reason,
        String appliedBy,
        String appliedByName,
        Instant createdAt) {
}
