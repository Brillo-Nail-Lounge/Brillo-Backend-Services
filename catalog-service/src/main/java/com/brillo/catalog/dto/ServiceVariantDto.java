package com.brillo.catalog.dto;

public record ServiceVariantDto(
        String serviceId,
        String label,
        Double price,
        String priceLabel,
        Boolean included,
        Boolean available) {
}
