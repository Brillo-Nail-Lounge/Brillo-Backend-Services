package com.brillo.catalog.dto;

import java.util.List;

/**
 * Request/response records for the owner-only catalog admin API. These remain
 * separate from the customer DTOs so the customer app contract stays stable.
 */
public final class AdminCatalogDtos {

    private AdminCatalogDtos() {
    }

    public record AdminCatalogResponse(
            List<AdminCategory> categories,
            List<AdminService> services,
            List<AdminAddOn> addOns,
            List<AdminOffer> offers,
            AdminStudio studio) {
    }

    public record AdminCategory(
            Long id,
            String key,
            String name,
            String description,
            String imageUrl,
            Integer sortOrder) {
    }

    public record AdminService(
            String groupKey,
            String name,
            String description,
            Double price,
            String imageUrl,
            String categoryKey,
            String categoryName,
            Integer durationMinutes,
            String stylistName,
            Integer sortOrder,
            Boolean available,
            List<AdminVariant> variants) {
    }

    public record AdminVariant(
            Long id,
            String label,
            Double price,
            String priceLabel,
            Boolean included,
            Boolean available) {
    }

    public record AdminAddOn(
            Long id,
            String name,
            Double price,
            String detail,
            String categoryKey,
            String categoryName,
            Boolean included,
            Boolean available,
            Integer sortOrder) {
    }

    public record AdminOffer(
            Long id,
            String badge,
            String title,
            String description,
            Double discountPercent,
            Integer minServices,
            Double minOrderAmount,
            Boolean firstBookingOnly,
            List<String> categoryKeys,
            Boolean active,
            Integer sortOrder) {
    }

    public record AdminStudio(
            String name,
            String tagline,
            String artist,
            String phone,
            String instagram,
            List<String> specialties) {
    }

    public record CategoryRequest(
            String name,
            String description,
            String imageUrl,
            Integer sortOrder) {
    }

    public record ServiceRequest(
            String name,
            String description,
            String categoryKey,
            String imageUrl,
            Integer durationMinutes,
            String stylistName,
            Integer sortOrder,
            List<VariantRequest> variants) {
    }

    public record VariantRequest(
            Long id,
            String label,
            Double price,
            String priceLabel,
            Boolean included,
            Boolean available) {
    }

    public record AddOnRequest(
            String name,
            Double price,
            String detail,
            String categoryKey,
            Boolean included,
            Boolean available,
            Integer sortOrder) {
    }

    public record OfferRequest(
            String badge,
            String title,
            String description,
            Double discountPercent,
            Integer minServices,
            Double minOrderAmount,
            Boolean firstBookingOnly,
            List<String> categoryKeys,
            Boolean active,
            Integer sortOrder) {
    }

    public record StudioRequest(
            String name,
            String tagline,
            String artist,
            String phone,
            String instagram,
            List<String> specialties) {
    }

    public record AvailabilityRequest(Boolean available) {
    }

    public record OkResponse(Boolean ok) {
    }
}
