package com.brillo.catalog.dto;

import java.util.List;

public record ServiceDto(
        String id,
        String name,
        String description,
        Double price,
        String imageUrl,
        String category,
        String categoryKey,
        Integer durationMinutes,
        String stylistName,
        List<ServiceVariantDto> variants) {
}
