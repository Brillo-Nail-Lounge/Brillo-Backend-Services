package com.brillo.booking.client;

public interface CatalogClient {

    /**
     * Fetches the service details needed to snapshot a booking.
     *
     * @throws com.brillo.booking.exception.ApiException when the service does
     *         not exist or the catalog is unavailable.
     */
    ServiceSnapshot getService(long serviceId);
}
