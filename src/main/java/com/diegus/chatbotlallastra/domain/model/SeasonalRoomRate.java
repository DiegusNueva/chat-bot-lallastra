package com.diegus.chatbotlallastra.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

public record SeasonalRoomRate(
        CatalogSeason season,
        BigDecimal basePrice,
        BigDecimal extraBedSupplement) {
    public SeasonalRoomRate {
        Objects.requireNonNull(season, "season must not be null");
        requireNonNegative(basePrice, "basePrice");
        requireNonNegative(extraBedSupplement, "extraBedSupplement");
    }

    private static void requireNonNegative(BigDecimal value, String name) {
        Objects.requireNonNull(value, name + " must not be null");
        if (value.signum() < 0) {
            throw new IllegalArgumentException(name + " must not be negative");
        }
    }
}
