package com.brillo.booking.client;

public record AddOnSnapshot(
        long id,
        String name,
        double price,
        boolean included) {
}
