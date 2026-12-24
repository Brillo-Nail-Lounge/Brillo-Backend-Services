package com.brillo.booking.dto;

import java.util.List;

public record TreatmentDto(
        String id,
        String name,
        String packageName,
        String stylistName,
        String date,
        String time,
        String status,
        double priceAmount,
        String note,
        InvoiceDto invoice) {
}
