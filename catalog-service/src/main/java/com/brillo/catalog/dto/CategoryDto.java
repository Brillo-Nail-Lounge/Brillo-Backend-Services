package com.brillo.catalog.dto;

public record CategoryDto(
        String key,
        String name,
        String description,
        String imageUrl) {
}
