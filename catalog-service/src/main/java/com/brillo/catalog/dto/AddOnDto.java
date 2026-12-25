package com.brillo.catalog.dto;

public record AddOnDto(
        String id,
        String name,
        Double price,
        String categoryKey,
        String detail,
        Boolean included) {
}
