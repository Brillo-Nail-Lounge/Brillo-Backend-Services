package com.brillo.catalog.dto;

import java.util.List;

public record ServicesResponseDto(
        List<ServiceDto> services,
        List<CategoryDto> categories,
        List<AddOnDto> addOns,
        List<OfferDto> offers,
        StudioDto studio) {
}
