package com.brillo.catalog.controller;

import com.brillo.catalog.dto.ServiceDto;
import com.brillo.catalog.entity.ServiceItem;
import com.brillo.catalog.repository.ServiceItemRepository;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Customer-app contract for the service catalog. The existing
 * /api/catalog/* endpoints remain available for other clients.
 */
@RestController
@RequestMapping("/api/services")
public class ServicesController {

    private final ServiceItemRepository serviceItemRepository;

    public ServicesController(ServiceItemRepository serviceItemRepository) {
        this.serviceItemRepository = serviceItemRepository;
    }

    @GetMapping
    public Map<String, List<ServiceDto>> getServices() {
        List<ServiceDto> services = serviceItemRepository
                .findAll(Sort.by(Sort.Direction.ASC, "sortOrder", "id"))
                .stream()
                .map(ServiceDto::from)
                .toList();
        return Map.of("services", services);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Object> getService(@PathVariable Long id) {
        return serviceItemRepository.findById(id)
                .<ResponseEntity<Object>>map(item -> ResponseEntity.ok(
                        Map.of("service", ServiceDto.from(item))))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Service not found.")));
    }
}
