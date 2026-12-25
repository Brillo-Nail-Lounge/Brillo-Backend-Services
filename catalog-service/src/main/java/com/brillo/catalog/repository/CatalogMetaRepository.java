package com.brillo.catalog.repository;

import com.brillo.catalog.entity.CatalogMeta;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogMetaRepository extends JpaRepository<CatalogMeta, String> {
}
