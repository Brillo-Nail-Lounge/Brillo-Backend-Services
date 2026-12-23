package com.brillo.catalog.dto;

import com.brillo.catalog.entity.ServiceItem;

public record ServiceDto(
        String id,
        String name,
        String description,
        Double price,
        String imageUrl) {

    public static ServiceDto from(ServiceItem item) {
        return new ServiceDto(
                String.valueOf(item.getId()),
                item.getName(),
                item.getDescription(),
                item.getPrice(),
                item.getImageUrl());
    }
}
