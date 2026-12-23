package com.brillo.staff.dto;

import com.brillo.staff.entity.Refund;
import com.brillo.staff.util.Money;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundDto(
        String id,
        String paymentId,
        BigDecimal amount,
        String reason,
        String status,
        String requestedBy,
        String approvedBy,
        Instant createdAt) {

    public static RefundDto from(Refund refund) {
        return new RefundDto(
                refund.getId(),
                refund.getPaymentId(),
                Money.round(refund.getAmount()),
                refund.getReason(),
                refund.getStatus(),
                refund.getRequestedBy(),
                refund.getApprovedBy(),
                refund.getCreatedAt());
    }
}
