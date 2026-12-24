package com.brillo.catalog.dto;

import java.util.List;

public record StudioDto(
        String name,
        String tagline,
        String artist,
        String phone,
        String instagram,
        List<String> specialties) {
}
