package com.diegus.chatbotlallastra.domain.model;

import java.util.List;
import java.util.Objects;

public record ReservationPolicyResult(
        ReservationPolicyOutcome outcome,
        AccommodationId accommodation,
        String roomName,
        BookingDestination destination,
        List<String> reasons) {

    public ReservationPolicyResult {
        Objects.requireNonNull(outcome, "outcome must not be null");
        destination = destination == null
                ? BookingDestination.none(BookingDestination.Reason.MISSING)
                : destination;
        reasons = List.copyOf(Objects.requireNonNull(reasons, "reasons must not be null"));
        if (roomName != null && roomName.isBlank()) {
            roomName = null;
        } else if (roomName != null) {
            roomName = roomName.strip();
        }
    }
}
