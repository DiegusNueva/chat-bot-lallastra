package com.diegus.chatbotlallastra.domain.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public record GuestIntent(
        Type type,
        AccommodationId accommodation,
        LocalDate checkIn,
        LocalDate checkOut,
        Integer adults,
        List<Integer> childrenAges,
        Boolean extraBed) {

    public GuestIntent(
            Type type,
            AccommodationId accommodation,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges) {
        this(type, accommodation, checkIn, checkOut, adults, childrenAges, null);
    }

    public GuestIntent {
        Objects.requireNonNull(type, "type must not be null");
        childrenAges = childrenAges == null ? List.of()
                : childrenAges.stream().anyMatch(age -> age == null || age < 0)
                        ? List.of() : List.copyOf(childrenAges);
        if ((checkIn == null) != (checkOut == null)) {
            checkIn = null;
            checkOut = null;
        } else if (checkIn != null && !checkOut.isAfter(checkIn)) {
            checkIn = null;
            checkOut = null;
        }
        if (adults != null && adults < 1) {
            adults = null;
        }
        if (type != Type.INFORMATION && type != Type.AVAILABILITY && type != Type.MIXED) {
            checkIn = null;
            checkOut = null;
            adults = null;
            childrenAges = List.of();
            extraBed = null;
        }
    }

    public enum Type {
        INFORMATION,
        AVAILABILITY,
        MIXED,
        CONVERSATIONAL,
        UNCLEAR,
        OUT_OF_SCOPE
    }
}
