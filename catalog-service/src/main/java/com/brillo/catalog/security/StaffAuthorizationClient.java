package com.brillo.catalog.security;

import com.brillo.catalog.exception.AdminApiException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Verifies a staff bearer token against the live staff-service session and
 * records catalog admin audit entries through staff-service. Introspection
 * makes revocation, account deactivation and role changes effective
 * immediately for catalog administration.
 */
@Component
public class StaffAuthorizationClient {

    public static final String CATALOG_MANAGE = "catalog:manage";
    private static final Logger log = LoggerFactory.getLogger(StaffAuthorizationClient.class);

    private final RestClient restClient;

    public StaffAuthorizationClient(
            @Value("${brillo.staff.base-url:http://localhost:8085}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    public AdminActor authorize(String authorizationHeader) {
        StaffMeResponse me;
        try {
            me = restClient.get()
                    .uri("/api/staff/me")
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .body(StaffMeResponse.class);
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (status == 401) {
                throw new AdminApiException(
                        HttpStatus.UNAUTHORIZED, "Staff session expired or invalid.");
            }
            if (status == 403) {
                throw new AdminApiException(
                        HttpStatus.FORBIDDEN, "Staff account is disabled.");
            }
            throw new AdminApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Staff authentication service is unavailable.");
        } catch (ResourceAccessException ex) {
            throw new AdminApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Staff authentication service is unavailable.");
        } catch (IllegalArgumentException ex) {
            throw new AdminApiException(HttpStatus.UNAUTHORIZED, "Staff authentication required.");
        }

        if (me == null || me.staff() == null || me.permissions() == null) {
            throw new AdminApiException(
                    HttpStatus.UNAUTHORIZED, "Staff session expired or invalid.");
        }
        if (!me.permissions().contains(CATALOG_MANAGE)) {
            throw new AdminApiException(
                    HttpStatus.FORBIDDEN,
                    "Only the salon owner can manage the catalog.");
        }
        return new AdminActor(
                me.staff().id(),
                me.staff().name(),
                me.staff().email(),
                me.staff().role(),
                me.permissions());
    }

    /** Best-effort audit write; a catalog mutation has already succeeded. */
    public void recordAudit(
            String authorizationHeader,
            String action,
            String entityType,
            String entityId,
            Map<String, Object> details) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            return;
        }
        try {
            restClient.post()
                    .uri("/api/staff/audit")
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new AuditWriteRequest(action, entityType, entityId, details))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException ex) {
            log.warn("Could not write catalog audit entry {}: {}", action, ex.getMessage());
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record StaffMeResponse(StaffInfo staff, String deviceId, List<String> permissions) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record StaffInfo(String id, String name, String email, String role) {
    }

    private record AuditWriteRequest(
            String action,
            String entityType,
            String entityId,
            Map<String, Object> details) {
    }
}
