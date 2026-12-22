package com.diegus.chatbotlallastra.domain.model;

import java.util.List;

public record GuestReply(
        String answer,
        List<SourceAttribution> sources,
        boolean grounded,
        boolean fallback,
        boolean confirmationRequired) {
    public GuestReply(String answer, List<SourceAttribution> sources, boolean grounded, boolean fallback) {
        this(answer, sources, grounded, fallback, false);
    }

    public GuestReply {
        if (answer == null || answer.isBlank()) {
            throw new IllegalArgumentException("Answer must not be blank");
        }
        sources = List.copyOf(sources);
        if (grounded && (fallback || sources.isEmpty())) {
            throw new IllegalArgumentException("Grounded answers require sources and cannot be fallbacks");
        }
        if (fallback && grounded) {
            throw new IllegalArgumentException("Fallback answers cannot be grounded");
        }
    }
}
