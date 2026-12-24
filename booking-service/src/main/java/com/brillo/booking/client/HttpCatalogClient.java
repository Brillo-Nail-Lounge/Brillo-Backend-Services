package com.brillo.booking.client;

import com.brillo.booking.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Calls catalog-service's internal endpoint, which includes stylistName and
 * price. The customer-facing /api/services DTO intentionally stays small.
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
        try {
            ServicePayload payload = restClient.get()
                    .uri("/api/catalog/services/{id}", serviceId)
                    .retrieve()
                    .body(ServicePayload.class);

            if (payload == null || payload.name() == null) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Service not found.");
            }

            return new ServiceSnapshot(
                    serviceId,
                    payload.name(),
                    payload.description() == null ? "" : payload.description(),
                    payload.price() == null ? 0.0 : payload.price(),
                    payload.stylistName() == null ? "Brillo Stylist" : payload.stylistName());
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
            String stylistName) {
    }
}
