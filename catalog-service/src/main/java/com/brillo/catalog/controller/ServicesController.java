package com.brillo.catalog.controller;

import com.brillo.catalog.dto.ServiceDetailResponseDto;
import com.brillo.catalog.dto.ServicesResponseDto;
import com.brillo.catalog.service.CatalogViewService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Customer-app contract for the service catalog. The existing
 * /api/catalog/* endpoints remain available for other clients.
 */
@RestController
@RequestMapping("/api/services")
public class ServicesController {

    private final CatalogViewService catalogViewService;

    public ServicesController(CatalogViewService catalogViewService) {
        this.catalogViewService = catalogViewService;
    }

    @GetMapping
    public ServicesResponseDto getServices() {
        return catalogViewService.getServices();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Object> getService(@PathVariable Long id) {
        return catalogViewService.getServiceDetail(id)
                .<ResponseEntity<Object>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Service not found.")));
    }
}
