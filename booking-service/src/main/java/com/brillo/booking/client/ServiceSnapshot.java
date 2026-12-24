package com.brillo.booking.client;

public record ServiceSnapshot(
        long id,
        String name,
        String description,
        double price,
        String stylistName) {
}
