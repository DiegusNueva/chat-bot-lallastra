package com.diegus.chatbotlallastra.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record AvailabilityResult(
        SourceType source,
        Boolean available,
        List<AvailableUnit> units,
        Instant checkedAt,
        boolean confirmationRequired) {

    public AvailabilityResult {
        if (source != SourceType.MISTER_PLAN && source != SourceType.BOOKING_OFFICIAL
                && source != SourceType.BOOKING_APIFY) {
            throw new IllegalArgumentException("Availability result requires an operational source");
        }
        units = List.copyOf(Objects.requireNonNull(units, "units must not be null"));
        Objects.requireNonNull(checkedAt, "checkedAt must not be null");
    }
}
