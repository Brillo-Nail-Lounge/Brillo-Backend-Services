package com.brillo.catalog.controller;

import com.brillo.catalog.dto.AdminCatalogDtos.AddOnRequest;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminAddOn;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminCatalogResponse;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminCategory;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminOffer;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminService;
import com.brillo.catalog.dto.AdminCatalogDtos.AdminStudio;
import com.brillo.catalog.dto.AdminCatalogDtos.AvailabilityRequest;
import com.brillo.catalog.dto.AdminCatalogDtos.CategoryRequest;
import com.brillo.catalog.dto.AdminCatalogDtos.OfferRequest;
import com.brillo.catalog.dto.AdminCatalogDtos.OkResponse;
import com.brillo.catalog.dto.AdminCatalogDtos.ServiceRequest;
import com.brillo.catalog.dto.AdminCatalogDtos.StudioRequest;
import com.brillo.catalog.security.AdminActor;
import com.brillo.catalog.security.StaffAuthorizationClient;
import com.brillo.catalog.service.AdminCatalogService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Owner-only catalog management API. Requests are authenticated and authorized
 * through staff-service introspection (catalog:manage, OWNER only).
 */
@RestController
@RequestMapping("/api/catalog/admin")
public class AdminCatalogController {

    private final AdminCatalogService catalogService;
    private final StaffAuthorizationClient authorizationClient;

    public AdminCatalogController(
            AdminCatalogService catalogService,
            StaffAuthorizationClient authorizationClient) {
        this.catalogService = catalogService;
        this.authorizationClient = authorizationClient;
    }

    @GetMapping("/catalog")
    public AdminCatalogResponse catalog() {
        return catalogService.getCatalog();
    }

    // MARK: - Services

    @PostMapping("/services")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminService createService(
            @RequestBody(required = false) ServiceRequest body,
            HttpServletRequest request) {
        AdminService service = catalogService.createService(body);
        audit(request, "catalog.service_created", "service", service.groupKey(),
                Map.of("name", service.name()));
        return service;
    }

    @PutMapping("/services/{groupKey}")
    public AdminService updateService(
            @PathVariable String groupKey,
            @RequestBody(required = false) ServiceRequest body,
            HttpServletRequest request) {
        AdminService service = catalogService.updateService(groupKey, body);
        audit(request, "catalog.service_updated", "service", service.groupKey(),
                Map.of("name", service.name()));
        return service;
    }

    @PatchMapping("/services/{groupKey}/availability")
    public AdminService updateServiceAvailability(
            @PathVariable String groupKey,
            @RequestBody(required = false) AvailabilityRequest body,
            HttpServletRequest request) {
        AdminService service = catalogService.updateServiceAvailability(groupKey, body);
        audit(request, "catalog.service_availability_changed", "service", groupKey,
                Map.of("available", Boolean.TRUE.equals(service.available())));
        return service;
    }

    @DeleteMapping("/services/{groupKey}")
    public OkResponse deleteService(
            @PathVariable String groupKey,
            HttpServletRequest request) {
        catalogService.deleteService(groupKey);
        audit(request, "catalog.service_deleted", "service", groupKey, Map.of());
        return new OkResponse(true);
    }

    // MARK: - Add-ons

    @PostMapping("/add-ons")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminAddOn createAddOn(
            @RequestBody(required = false) AddOnRequest body,
            HttpServletRequest request) {
        AdminAddOn addOn = catalogService.createAddOn(body);
        audit(request, "catalog.addon_created", "add_on", String.valueOf(addOn.id()),
                Map.of("name", addOn.name()));
        return addOn;
    }

    @PutMapping("/add-ons/{id}")
    public AdminAddOn updateAddOn(
            @PathVariable Long id,
            @RequestBody(required = false) AddOnRequest body,
            HttpServletRequest request) {
        AdminAddOn addOn = catalogService.updateAddOn(id, body);
        audit(request, "catalog.addon_updated", "add_on", String.valueOf(addOn.id()),
                Map.of("name", addOn.name()));
        return addOn;
    }

    @DeleteMapping("/add-ons/{id}")
    public OkResponse deleteAddOn(
            @PathVariable Long id,
            HttpServletRequest request) {
        catalogService.deleteAddOn(id);
        audit(request, "catalog.addon_deleted", "add_on", String.valueOf(id), Map.of());
        return new OkResponse(true);
    }

    // MARK: - Categories

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminCategory createCategory(
            @RequestBody(required = false) CategoryRequest body,
            HttpServletRequest request) {
        AdminCategory category = catalogService.createCategory(body);
        audit(request, "catalog.category_created", "category", category.key(),
                Map.of("name", category.name()));
        return category;
    }

    @PutMapping("/categories/{categoryKey}")
    public AdminCategory updateCategory(
            @PathVariable String categoryKey,
            @RequestBody(required = false) CategoryRequest body,
            HttpServletRequest request) {
        AdminCategory category = catalogService.updateCategory(categoryKey, body);
        audit(request, "catalog.category_updated", "category", category.key(),
                Map.of("name", category.name()));
        return category;
    }

    @DeleteMapping("/categories/{categoryKey}")
    public OkResponse deleteCategory(
            @PathVariable String categoryKey,
            HttpServletRequest request) {
        catalogService.deleteCategory(categoryKey);
        audit(request, "catalog.category_deleted", "category", categoryKey, Map.of());
        return new OkResponse(true);
    }

    // MARK: - Offers

    @PostMapping("/offers")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminOffer createOffer(
            @RequestBody(required = false) OfferRequest body,
            HttpServletRequest request) {
        AdminOffer offer = catalogService.createOffer(body);
        audit(request, "catalog.offer_created", "offer", String.valueOf(offer.id()),
                Map.of("title", offer.title()));
        return offer;
    }

    @PutMapping("/offers/{id}")
    public AdminOffer updateOffer(
            @PathVariable Long id,
            @RequestBody(required = false) OfferRequest body,
            HttpServletRequest request) {
        AdminOffer offer = catalogService.updateOffer(id, body);
        audit(request, "catalog.offer_updated", "offer", String.valueOf(offer.id()),
                Map.of("title", offer.title()));
        return offer;
    }

    @DeleteMapping("/offers/{id}")
    public OkResponse deleteOffer(
            @PathVariable Long id,
            HttpServletRequest request) {
        catalogService.deleteOffer(id);
        audit(request, "catalog.offer_deleted", "offer", String.valueOf(id), Map.of());
        return new OkResponse(true);
    }

    // MARK: - Studio

    @PutMapping("/studio")
    public AdminStudio updateStudio(
            @RequestBody(required = false) StudioRequest body,
            HttpServletRequest request) {
        AdminStudio studio = catalogService.updateStudio(body);
        audit(request, "catalog.studio_updated", "studio", "studio",
                Map.of("name", studio.name()));
        return studio;
    }

    private void audit(
            HttpServletRequest request,
            String action,
            String entityType,
            String entityId,
            Map<String, Object> details) {
        AdminActor actor = (AdminActor) request.getAttribute(AdminActor.ATTRIBUTE);
        if (actor == null) {
            return;
        }
        authorizationClient.recordAudit(
                request.getHeader(HttpHeaders.AUTHORIZATION),
                action,
                entityType,
                entityId,
                details);
    }
}
