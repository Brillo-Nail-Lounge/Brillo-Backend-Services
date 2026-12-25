package com.brillo.booking.client;

import java.util.List;

public interface CatalogClient {

    /**
     * Fetches the service details needed to snapshot a booking.
     *
     * @throws com.brillo.booking.exception.ApiException when the service does
     *         not exist or the catalog is unavailable.
     */
    ServiceSnapshot getService(long serviceId);

    /**
     * Resolves selected add-ons for pricing/description snapshots. The default
     * keeps older test doubles and mock clients source compatible.
     */
    default List<AddOnSnapshot> getAddOns(List<Long> addOnIds) {
        return List.of();
    }
}
