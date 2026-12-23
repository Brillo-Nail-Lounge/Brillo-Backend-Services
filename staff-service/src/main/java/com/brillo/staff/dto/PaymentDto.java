package com.brillo.staff.dto;

import com.brillo.staff.entity.Payment;
import com.brillo.staff.util.Money;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentDto(
        String id,
        String bookingId,
        BigDecimal amount,
        BigDecimal refunded,
        String mode,
        String reference,
        String status,
        String recordedBy,
        String deviceId,
        Instant createdAt) {

    public static PaymentDto from(Payment payment, BigDecimal refunded) {
        return new PaymentDto(
                payment.getId(),
                payment.getBookingId(),
                Money.round(payment.getAmount()),
                Money.round(refunded),
                payment.getMode(),
                payment.getReference(),
                payment.getStatus(),
                payment.getRecordedBy(),
                payment.getDeviceId(),
                payment.getCreatedAt());
    }
}
