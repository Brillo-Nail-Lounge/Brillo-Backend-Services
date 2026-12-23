package com.brillo.staff.dto;

import java.util.List;

public record QueueDetailResponse(
        QueueBookingDto booking,
        List<PaymentDto> payments,
        List<DiscountDto> discounts) {
}
