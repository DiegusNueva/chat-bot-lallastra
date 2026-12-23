package com.diegus.chatbotlallastra.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

public record SeasonalApartmentRate(
        CatalogSeason season,
        BigDecimal nightlyPrice) {
    public SeasonalApartmentRate {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(nightlyPrice, "nightlyPrice must not be null");
        if (nightlyPrice.signum() < 0) {
            throw new IllegalArgumentException("nightlyPrice must not be negative");
        }
    }
}
