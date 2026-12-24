package com.brillo.booking.dto;

import java.util.List;

public record CreateBookingRequest(
        String serviceId,
        String date,
        String time,
        List<String> addOnIds) {

    public CreateBookingRequest(String serviceId, String date, String time) {
        this(serviceId, date, time, null);
    }
}
