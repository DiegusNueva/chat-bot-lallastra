package com.diegus.chatbotlallastra.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

public record SeasonalApartmentRate(
        CatalogSeason season,
        BigDecimal nightlyPrice,
        BigDecimal extraBedSupplement) {
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    public SeasonalApartmentRate(CatalogSeason season, BigDecimal nightlyPrice) {
        this(season, nightlyPrice, ZERO);
    }

    public SeasonalApartmentRate {
        Objects.requireNonNull(season, "season must not be null");
        requireNonNegative(nightlyPrice, "nightlyPrice");
        requireNonNegative(extraBedSupplement, "extraBedSupplement");
    }

    private static void requireNonNegative(BigDecimal value, String name) {
        Objects.requireNonNull(value, name + " must not be null");
        if (value.signum() < 0) {
            throw new IllegalArgumentException(name + " must not be negative");
        }
    }
}
