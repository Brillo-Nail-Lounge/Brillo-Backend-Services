package com.brillo.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Customer-visible discount offer shown in the apps and on service details.
 * Structured rules let owners edit the percent, eligibility and category
 * scope without changing the customer offer card contract.
 */
@Entity
@Table(name = "catalog_offers")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CatalogOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String badge;
    private String title;

    @Column(length = 1000)
    private String description;

    private Double discountPercent;
    private Integer minServices;
    private Double minOrderAmount;
    private Boolean firstBookingOnly;

    /** Comma-separated category keys; blank means all main services. */
    @Column(length = 1000)
    private String categoryKeys;

    private Boolean active;
    private Integer sortOrder;
}
