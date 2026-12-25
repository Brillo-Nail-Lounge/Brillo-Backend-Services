package com.brillo.catalog.repository;

import com.brillo.catalog.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    Optional<Category> findByCategoryKey(String categoryKey);

    boolean existsByCategoryKey(String categoryKey);
}
