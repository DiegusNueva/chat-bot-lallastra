package com.diegus.chatbotlallastra.domain.model;

import java.util.Locale;
import java.util.Objects;

public record AccommodationFact(
        String key,
        GuestInformationCategory category,
        AccommodationScope scope,
        String titleEs,
        String titleEn,
        String contentEs,
        String contentEn,
        int sortOrder) {

    public AccommodationFact {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
        Objects.requireNonNull(category, "category must not be null");
        Objects.requireNonNull(scope, "scope must not be null");
        requireText(titleEs, "titleEs");
        requireText(titleEn, "titleEn");
        requireText(contentEs, "contentEs");
        requireText(contentEn, "contentEn");
        if (sortOrder < 0) {
            throw new IllegalArgumentException("sortOrder must not be negative");
        }
    }

    public String title(Locale language) {
        return isSpanish(language) ? titleEs : titleEn;
    }

    public String content(Locale language) {
        return isSpanish(language) ? contentEs : contentEn;
    }

    private static boolean isSpanish(Locale language) {
        return language != null && "es".equalsIgnoreCase(language.getLanguage());
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
