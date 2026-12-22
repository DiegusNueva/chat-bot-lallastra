package com.diegus.chatbotlallastra.domain.model;

import java.net.URI;
import java.util.Objects;

public record SourceAttribution(SourceType type, String label, String reference) {
    public SourceAttribution {
        Objects.requireNonNull(type, "type must not be null");
        if (label == null || label.isBlank()) {
            throw new IllegalArgumentException("Source label must not be blank");
        }
        if (reference != null) {
            URI uri = URI.create(reference);
            if (!uri.isAbsolute() || !("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()))) {
                throw new IllegalArgumentException("Source reference must be an absolute web URL");
            }
        }
    }
}
