package com.brillo.staff.dto;

import java.math.BigDecimal;

public record BookingBalanceDto(String id, BigDecimal total, BigDecimal paid, BigDecimal balance) {
}
