package com.diegus.chatbotlallastra.domain.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public record CatalogApartment(
        int id,
        int capacity,
        BigDecimal fourGuestSupplement,
        boolean permitsExtraBed,
        List<SeasonalApartmentRate> rates) {
    public CatalogApartment {
        if (id <= 0 || capacity <= 0) {
            throw new IllegalArgumentException("id and capacity must be positive");
        }
        Objects.requireNonNull(fourGuestSupplement, "fourGuestSupplement must not be null");
        if (fourGuestSupplement.signum() < 0) {
            throw new IllegalArgumentException("fourGuestSupplement must not be negative");
        }
        rates = List.copyOf(Objects.requireNonNull(rates, "rates must not be null"));
    }
}
