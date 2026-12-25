package com.brillo.catalog.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Internal catalog settings marker so brochure seed data is only inserted once
 * and never overwrites owner-managed catalog changes after a restart.
 */
@Entity
@Table(name = "catalog_meta")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CatalogMeta {

    @Id
    private String metaKey;

    private String metaValue;
}
