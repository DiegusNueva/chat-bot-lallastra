package com.diegus.chatbotlallastra.domain.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public record AvailabilityQuery(
        LocalDate checkIn,
        LocalDate checkOut,
        int adults,
        List<Integer> childrenAges,
        AccommodationId accommodationType) {

    public AvailabilityQuery {
        Objects.requireNonNull(checkIn, "checkIn is required");
        Objects.requireNonNull(checkOut, "checkOut is required");
        Objects.requireNonNull(accommodationType, "accommodationType is required");
        if (!checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException("checkOut must be after checkIn");
        }
        if (adults <= 0) {
            throw new IllegalArgumentException("adults must be positive");
        }
        if (childrenAges != null) {
            if (childrenAges.stream().anyMatch(age -> age == null || age < 0)) {
                throw new IllegalArgumentException("childrenAges must contain non-negative ages");
            }
            childrenAges = List.copyOf(childrenAges);
        }
    }

    public String accommodationTypeValue() {
        return switch (accommodationType) {
            case HOTEL_RURAL -> "hotel-rural";
            case APARTAMENTOS -> "apartamentos";
        };
    }
}
