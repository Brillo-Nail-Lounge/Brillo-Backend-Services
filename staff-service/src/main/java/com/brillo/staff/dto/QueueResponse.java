package com.brillo.staff.dto;

import java.util.List;
import java.util.Map;

public record QueueResponse(String date, Map<String, Integer> counts, List<QueueBookingDto> bookings) {
}
