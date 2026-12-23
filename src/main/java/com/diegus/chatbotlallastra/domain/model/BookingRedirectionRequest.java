package com.diegus.chatbotlallastra.domain.model;

import java.util.Locale;
import java.util.Objects;

public record BookingRedirectionRequest(
        String roomName,
        Locale language) {

    public BookingRedirectionRequest {
        if (roomName == null || roomName.isBlank()) {
            throw new IllegalArgumentException("roomName must not be blank");
        }
        roomName = roomName.strip();
        Objects.requireNonNull(language, "language must not be null");
    }
}
