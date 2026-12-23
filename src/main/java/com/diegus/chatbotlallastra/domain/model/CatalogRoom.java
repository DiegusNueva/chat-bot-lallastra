package com.diegus.chatbotlallastra.domain.model;

import java.util.List;
import java.util.Objects;

public record CatalogRoom(
        int id,
        String name,
        boolean listedAsAvailable,
        String type,
        boolean permitsExtraBed,
        List<SeasonalRoomRate> rates) {
    public CatalogRoom(
            int id,
            boolean listedAsAvailable,
            String type,
            boolean permitsExtraBed,
            List<SeasonalRoomRate> rates) {
        this(id, type, listedAsAvailable, type, permitsExtraBed, rates);
    }

    public CatalogRoom {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("type must not be blank");
        }
        rates = List.copyOf(Objects.requireNonNull(rates, "rates must not be null"));
    }
}
