package com.brillo.catalog.controller;

import com.brillo.catalog.entity.Category;
import com.brillo.catalog.entity.ServiceItem;
import com.brillo.catalog.repository.CategoryRepository;
import com.brillo.catalog.repository.ServiceItemRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ServiceItemRepository serviceItemRepository;

    @GetMapping("/categories")
    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }

    @GetMapping("/services")
    public List<ServiceItem> getAllServices() {
        return serviceItemRepository.findAll();
    }

    @GetMapping("/services/{id}")
    public ResponseEntity<ServiceItem> getServiceById(@PathVariable Long id) {
        return serviceItemRepository.findById(id)
                .filter(item -> !Boolean.FALSE.equals(item.getAvailable()))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
