package com.brillo.booking.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class BookingRequest {
    private Long userId;
    private Long serviceId;
    private LocalDateTime bookingTime;
}
