package com.diegus.chatbotlallastra.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record ConversationSession(
        UUID sessionId,
        AccommodationId accommodation,
        LocalDate arrivalDate,
        LocalDate departureDate,
        Integer adults,
        List<Integer> childrenAges,
        boolean extraBed,
        LanguageCode language,
        Instant createdAt,
        Instant lastActivityAt,
        Instant expiresAt) {

    public ConversationSession(
            UUID sessionId,
            AccommodationId accommodation,
            LocalDate arrivalDate,
            LocalDate departureDate,
            Integer adults,
            List<Integer> childrenAges,
            LanguageCode language,
            Instant createdAt,
            Instant lastActivityAt,
            Instant expiresAt) {
        this(sessionId, accommodation, arrivalDate, departureDate, adults, childrenAges, false,
                language, createdAt, lastActivityAt, expiresAt);
    }

    public ConversationSession {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(childrenAges, "childrenAges must not be null");
        Objects.requireNonNull(language, "language must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(lastActivityAt, "lastActivityAt must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        childrenAges = List.copyOf(childrenAges);

        if ((arrivalDate == null) != (departureDate == null)) {
            throw new IllegalArgumentException("Arrival and departure dates must be provided together");
        }
        if (arrivalDate != null && !departureDate.isAfter(arrivalDate)) {
            throw new IllegalArgumentException("Departure date must be after arrival date");
        }
        if (adults != null && adults < 1) {
            throw new IllegalArgumentException("Adults must be positive");
        }
        if (childrenAges.stream().anyMatch(age -> age == null || age < 0)) {
            throw new IllegalArgumentException("Children ages must be non-negative");
        }
        if (lastActivityAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("Last activity must not precede session creation");
        }
        if (!expiresAt.equals(SessionRetentionPolicy.fixed().expirationFrom(lastActivityAt))) {
            throw new IllegalArgumentException("Expiry must be 30 days after last activity");
        }
    }

    public ConversationSession recordActivity(Instant activityAt, SessionRetentionPolicy retentionPolicy) {
        Objects.requireNonNull(activityAt, "activityAt must not be null");
        Objects.requireNonNull(retentionPolicy, "retentionPolicy must not be null");
        if (activityAt.isBefore(lastActivityAt)) {
            throw new IllegalArgumentException("Activity time must not move backwards");
        }
        return new ConversationSession(
                sessionId,
                accommodation,
                arrivalDate,
                departureDate,
                adults,
                childrenAges,
                extraBed,
                language,
                createdAt,
                activityAt,
                retentionPolicy.expirationFrom(activityAt));
    }

    public ConversationSession withRelevantContext(
            AccommodationId newAccommodation,
            LocalDate newArrivalDate,
            LocalDate newDepartureDate,
            Integer newAdults,
            List<Integer> newChildrenAges,
            LanguageCode newLanguage,
            Instant activityAt,
            SessionRetentionPolicy retentionPolicy) {
        return withRelevantContext(
                newAccommodation, newArrivalDate, newDepartureDate, newAdults, newChildrenAges,
                extraBed, newLanguage, activityAt, retentionPolicy);
    }

    public ConversationSession withRelevantContext(
            AccommodationId newAccommodation,
            LocalDate newArrivalDate,
            LocalDate newDepartureDate,
            Integer newAdults,
            List<Integer> newChildrenAges,
            boolean newExtraBed,
            LanguageCode newLanguage,
            Instant activityAt,
            SessionRetentionPolicy retentionPolicy) {
        Objects.requireNonNull(activityAt, "activityAt must not be null");
        Objects.requireNonNull(retentionPolicy, "retentionPolicy must not be null");
        if (activityAt.isBefore(lastActivityAt)) {
            throw new IllegalArgumentException("Activity time must not move backwards");
        }
        return new ConversationSession(
                sessionId,
                newAccommodation,
                newArrivalDate,
                newDepartureDate,
                newAdults,
                newChildrenAges,
                newExtraBed,
                newLanguage,
                createdAt,
                activityAt,
                retentionPolicy.expirationFrom(activityAt));
    }
}
