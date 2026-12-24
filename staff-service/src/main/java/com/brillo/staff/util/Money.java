package com.brillo.staff.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {

    public static final BigDecimal ZERO = new BigDecimal("0.00");
    public static final BigDecimal TOLERANCE = new BigDecimal("0.005");

    private Money() {
    }

    public static BigDecimal round(BigDecimal value) {
        if (value == null) {
            return ZERO;
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal nonNegative(BigDecimal value) {
        if (value == null || value.signum() < 0) {
            return ZERO;
        }
        return round(value);
    }

    public static BigDecimal max(BigDecimal value, BigDecimal minimum) {
        if (value == null || value.compareTo(minimum) < 0) {
            return minimum;
        }
        return value;
    }
}
