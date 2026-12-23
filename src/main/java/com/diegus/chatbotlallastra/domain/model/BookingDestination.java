package com.diegus.chatbotlallastra.domain.model;

public record BookingDestination(
        Kind kind,
        String url,
        Reason reason) {

    public BookingDestination {
        if (kind == null || reason == null) {
            throw new IllegalArgumentException("kind and reason must not be null");
        }
        if (kind == Kind.NONE) {
            if (url != null && !url.isBlank()) {
                throw new IllegalArgumentException("NONE destination must not contain a URL");
            }
            url = null;
        } else if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Configured destination must contain a URL");
        } else {
            url = url.strip();
        }
    }

    public static BookingDestination none(Reason reason) {
        return new BookingDestination(Kind.NONE, null, reason);
    }

    public enum Kind {
        DEEP_LINK,
        WIDGET,
        NONE
    }

    public enum Reason {
        CONFIGURED,
        MISSING,
        INVALID_URL
    }
}
