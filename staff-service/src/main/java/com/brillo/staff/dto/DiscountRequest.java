package com.brillo.staff.dto;

import java.math.BigDecimal;

public record DiscountRequest(BigDecimal amount, String reason) {
}
