package com.brillo.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Single-row studio profile shown to customers on the Book and service detail
 * screens.
 */
@Entity
@Table(name = "studio_profile")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudioProfile {

    @Id
    private Long id;

    private String name;
    private String tagline;
    private String artist;
    private String phone;
    private String instagram;

    /** Comma-separated specialties. */
    @Column(length = 1000)
    private String specialties;
}
