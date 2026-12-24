package com.brillo.catalog.dto;

import java.util.List;

public record ServiceDetailResponseDto(
        ServiceDto service,
        List<AddOnDto> addOns,
        List<OfferDto> offers,
        StudioDto studio) {
}
