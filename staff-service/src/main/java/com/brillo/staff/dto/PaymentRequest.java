package com.brillo.staff.dto;

import java.math.BigDecimal;

public record PaymentRequest(BigDecimal amount, String mode, String reference) {
}
