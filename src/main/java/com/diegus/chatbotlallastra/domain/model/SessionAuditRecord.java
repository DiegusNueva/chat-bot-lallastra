package com.diegus.chatbotlallastra.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record SessionAuditRecord(UUID sessionId, String sourceId, String outcome, Instant createdAt) {

    public SessionAuditRecord {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(sourceId, "sourceId must not be null");
        Objects.requireNonNull(outcome, "outcome must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        if (sourceId.isBlank() || outcome.isBlank()) {
            throw new IllegalArgumentException("Source and outcome must not be blank");
        }
    }
}
