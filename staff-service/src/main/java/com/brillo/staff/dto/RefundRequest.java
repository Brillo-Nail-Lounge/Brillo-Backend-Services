package com.brillo.staff.dto;

import java.math.BigDecimal;

public record RefundRequest(BigDecimal amount, String reason) {
}
