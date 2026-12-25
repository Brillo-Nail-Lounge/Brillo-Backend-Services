package com.brillo.booking.client;

import com.brillo.booking.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;

/**
 * Calls catalog-service's internal endpoint, which includes stylistName,
 * price and add-on metadata. The customer-facing /api/services DTO stays
 * grouped for the apps.
 */
@Component
public class HttpCatalogClient implements CatalogClient {

    private final RestClient restClient;

    public HttpCatalogClient(
            @Value("${brillo.catalog.url:http://localhost:8082}") String catalogUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(catalogUrl)
                .build();
    }

    @Override
    public ServiceSnapshot getService(long serviceId) {
        ServicePayload payload = fetch(serviceId);
        if (payload == null
                || payload.name() == null
                || "ADD_ON".equalsIgnoreCase(payload.kind())
                || Boolean.FALSE.equals(payload.available())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Service not found.");
        }

        return new ServiceSnapshot(
                serviceId,
                payload.name(),
                payload.description() == null ? "" : payload.description(),
                payload.price() == null ? 0.0 : payload.price(),
                payload.stylistName() == null ? "Brillo Stylist" : payload.stylistName());
    }

    @Override
    public List<AddOnSnapshot> getAddOns(List<Long> addOnIds) {
        if (addOnIds == null || addOnIds.isEmpty()) {
            return List.of();
        }
        List<AddOnSnapshot> result = new ArrayList<>();
        for (Long addOnId : addOnIds) {
            ServicePayload payload;
            try {
                payload = fetch(addOnId);
            } catch (ApiException ex) {
                if (ex.getStatus() == HttpStatus.NOT_FOUND) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "One or more selected add-ons are unavailable.");
                }
                throw ex;
            }
            if (payload == null
                    || payload.name() == null
                    || !"ADD_ON".equalsIgnoreCase(payload.kind())
                    || Boolean.FALSE.equals(payload.available())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "One or more selected add-ons are unavailable.");
            }
            boolean included = Boolean.TRUE.equals(payload.included());
            double price = included || payload.price() == null ? 0.0 : payload.price();
            result.add(new AddOnSnapshot(addOnId, payload.name(), price, included));
        }
        return result;
    }

    private ServicePayload fetch(long id) {
        try {
            return restClient.get()
                    .uri("/api/catalog/services/{id}", id)
                    .retrieve()
                    .body(ServicePayload.class);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Service not found.");
        } catch (RestClientException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Service catalog is unavailable.");
        }
    }

    private record ServicePayload(
            Long id,
            String name,
            String description,
            Double price,
            String stylistName,
            String kind,
            Boolean available,
            Boolean included) {
    }
}
