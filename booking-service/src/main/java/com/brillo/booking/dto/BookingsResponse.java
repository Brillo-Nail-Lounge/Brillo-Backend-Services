package com.brillo.booking.dto;

import java.util.List;

public record BookingsResponse(List<BookingDto> bookings) {
}
