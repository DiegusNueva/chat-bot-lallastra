package com.diegus.chatbotlallastra.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public final class SessionRetentionPolicy {

    private static final Duration RETENTION_PERIOD = Duration.ofDays(30);
    private static final SessionRetentionPolicy FIXED = new SessionRetentionPolicy();

    private SessionRetentionPolicy() {
    }

    public static SessionRetentionPolicy fixed() {
        return FIXED;
    }

    public Duration retentionPeriod() {
        return RETENTION_PERIOD;
    }

    public Instant expirationFrom(Instant lastActivityAt) {
        return Objects.requireNonNull(lastActivityAt, "lastActivityAt must not be null")
                .plus(RETENTION_PERIOD);
    }

    public boolean isExpired(Instant lastActivityAt, Instant now) {
        return expirationFrom(lastActivityAt).isBefore(Objects.requireNonNull(now, "now must not be null"));
    }
}
