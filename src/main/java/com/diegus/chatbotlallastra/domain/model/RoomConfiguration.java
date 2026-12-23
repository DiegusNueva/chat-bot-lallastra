package com.diegus.chatbotlallastra.domain.model;

import java.util.Locale;

public record RoomConfiguration(
        String context,
        String mode,
        Integer bedCount,
        Integer bedWidthCm,
        int capacity,
        boolean extraBed) {

    public RoomConfiguration {
        if (context == null || context.isBlank()) {
            throw new IllegalArgumentException("context must not be blank");
        }
        if (mode == null || mode.isBlank()) {
            throw new IllegalArgumentException("mode must not be blank");
        }
        context = context.strip().toUpperCase(Locale.ROOT);
        mode = mode.strip().toUpperCase(Locale.ROOT);
        if (!context.equals("CATALOG") && !context.equals("MISTER_PLAN")) {
            throw new IllegalArgumentException("Unsupported room configuration context");
        }
        if (!mode.equals("INDIVIDUAL") && !mode.equals("DOBLE") && !mode.equals("TRIPLE")) {
            throw new IllegalArgumentException("Unsupported room configuration mode");
        }
        if (bedCount != null && bedCount <= 0) {
            throw new IllegalArgumentException("bedCount must be positive when supplied");
        }
        if (bedWidthCm != null && bedWidthCm <= 0) {
            throw new IllegalArgumentException("bedWidthCm must be positive when supplied");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
    }
}
