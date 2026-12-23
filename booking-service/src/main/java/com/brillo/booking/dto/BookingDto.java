package com.brillo.booking.dto;

import com.brillo.booking.entity.Booking;

public record BookingDto(
        String id,
        String serviceId,
        String serviceName,
        String stylistName,
        String date,
        String time,
        String status) {

    public static BookingDto from(Booking booking) {
        return new BookingDto(
                booking.getId(),
                booking.getServiceId() == null ? null : String.valueOf(booking.getServiceId()),
                booking.getServiceName(),
                booking.getStylistName(),
                booking.getDate(),
                booking.getTime(),
                booking.getStatus());
    }
}
