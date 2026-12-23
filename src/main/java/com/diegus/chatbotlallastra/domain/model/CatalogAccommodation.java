package com.diegus.chatbotlallastra.domain.model;

import java.util.Objects;

public record CatalogAccommodation(
        int id,
        AccommodationId accommodation,
        String name,
        String description) {
    public CatalogAccommodation {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive");
        }
        Objects.requireNonNull(accommodation, "accommodation must not be null");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (description == null) {
            throw new IllegalArgumentException("description must not be null");
        }
    }
}
