package com.brillo.catalog.repository;

import com.brillo.catalog.entity.ServiceItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServiceItemRepository extends JpaRepository<ServiceItem, Long> {
    List<ServiceItem> findByCategoryId(Long categoryId);

    List<ServiceItem> findByGroupKey(String groupKey);

    boolean existsByGroupKey(String groupKey);

    long countByCategoryKey(String categoryKey);
}
