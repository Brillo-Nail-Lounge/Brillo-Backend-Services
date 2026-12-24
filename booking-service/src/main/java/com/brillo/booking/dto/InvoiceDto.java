package com.brillo.booking.dto;

import java.util.List;

public record InvoiceDto(
        String invoiceNumber,
        String billingDate,
        String customerName,
        String paymentStatus,
        String paymentMode,
        List<InvoiceLineItemDto> lineItems,
        double discount,
        double cgstRate,
        double sgstRate) {
}
