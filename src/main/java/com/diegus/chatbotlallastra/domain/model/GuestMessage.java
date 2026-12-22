package com.diegus.chatbotlallastra.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record GuestMessage(UUID messageId, UUID sessionId, MessageRole role, String content, Instant createdAt) {

    public GuestMessage {
        Objects.requireNonNull(messageId, "messageId must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(role, "role must not be null");
        Objects.requireNonNull(content, "content must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        if (content.isBlank()) {
            throw new IllegalArgumentException("Message content must not be blank");
        }
    }
}
