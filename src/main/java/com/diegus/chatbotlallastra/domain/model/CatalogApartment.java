package com.diegus.chatbotlallastra.domain.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public record CatalogApartment(
        int id,
        String name,
        int capacity,
        BigDecimal fourGuestSupplement,
        boolean permitsExtraBed,
        List<SeasonalApartmentRate> rates,
        List<ReservationChannelPolicy> channelPolicies) {
    public CatalogApartment(
            int id,
            String name,
            int capacity,
            BigDecimal fourGuestSupplement,
            boolean permitsExtraBed,
            List<SeasonalApartmentRate> rates) {
        this(id, name, capacity, fourGuestSupplement, permitsExtraBed, rates, List.of());
    }

    public CatalogApartment(
            int id,
            int capacity,
            BigDecimal fourGuestSupplement,
            boolean permitsExtraBed,
            List<SeasonalApartmentRate> rates) {
        this(id, "Apartamento " + id, capacity, fourGuestSupplement, permitsExtraBed, rates, List.of());
    }

    public CatalogApartment {
        if (id <= 0 || capacity <= 0) {
            throw new IllegalArgumentException("id and capacity must be positive");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        Objects.requireNonNull(fourGuestSupplement, "fourGuestSupplement must not be null");
        if (fourGuestSupplement.signum() < 0) {
            throw new IllegalArgumentException("fourGuestSupplement must not be negative");
        }
        rates = List.copyOf(Objects.requireNonNull(rates, "rates must not be null"));
        channelPolicies = List.copyOf(Objects.requireNonNull(
                channelPolicies, "channelPolicies must not be null"));
    }
}
