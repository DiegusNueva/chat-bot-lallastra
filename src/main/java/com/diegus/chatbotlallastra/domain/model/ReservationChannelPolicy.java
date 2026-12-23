package com.diegus.chatbotlallastra.domain.model;

import java.util.Objects;

public record ReservationChannelPolicy(
        ReservationChannel channel,
        boolean reservable,
        String reason) {

    public ReservationChannelPolicy {
        Objects.requireNonNull(channel, "channel must not be null");
        if (reason != null && reason.isBlank()) {
            reason = null;
        } else if (reason != null) {
            reason = reason.strip();
        }
    }
}
