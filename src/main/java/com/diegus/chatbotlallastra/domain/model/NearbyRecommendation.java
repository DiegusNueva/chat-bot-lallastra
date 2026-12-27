package com.diegus.chatbotlallastra.domain.model;

import java.util.Locale;
import java.util.Objects;

public record NearbyRecommendation(
        String key,
        AccommodationId accommodation,
        RecommendationKind kind,
        String name,
        String descriptionEs,
        String descriptionEn,
        Integer walkingMinutes,
        RecommendationLabel label,
        String locationContext,
        int sortOrder) {

    public NearbyRecommendation {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
        Objects.requireNonNull(accommodation, "accommodation must not be null");
        Objects.requireNonNull(kind, "kind must not be null");
        requireText(name, "name");
        requireText(descriptionEs, "descriptionEs");
        requireText(descriptionEn, "descriptionEn");
        if (walkingMinutes != null && walkingMinutes < 0) {
            throw new IllegalArgumentException("walkingMinutes must not be negative");
        }
        if (sortOrder < 0) {
            throw new IllegalArgumentException("sortOrder must not be negative");
        }
    }

    public String description(Locale language) {
        return language != null && "es".equalsIgnoreCase(language.getLanguage())
                ? descriptionEs : descriptionEn;
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
