package com.diegus.chatbotlallastra.domain.model;

import java.util.Objects;

public enum AccommodationScope {
    HOTEL,
    APARTMENTS,
    BOTH;

    public boolean includes(AccommodationId accommodation) {
        Objects.requireNonNull(accommodation, "accommodation must not be null");
        return this == BOTH
                || this == accommodationScopeFor(accommodation);
    }

    public static AccommodationScope accommodationScopeFor(AccommodationId accommodation) {
        Objects.requireNonNull(accommodation, "accommodation must not be null");
        return accommodation == AccommodationId.HOTEL_RURAL ? HOTEL : APARTMENTS;
    }
}
