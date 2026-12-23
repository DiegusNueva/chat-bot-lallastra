package com.diegus.chatbotlallastra.domain.model;

import java.util.Objects;
import java.util.UUID;

public record ReservationPolicyRequest(
        UUID sessionId,
        String guestMessage,
        AccommodationId accommodation,
        ConversationSession context) {

    public ReservationPolicyRequest {
        if (guestMessage == null || guestMessage.isBlank()) {
            throw new IllegalArgumentException("guestMessage must not be blank");
        }
        guestMessage = guestMessage.strip();
        if (context != null && sessionId != null && !Objects.equals(sessionId, context.sessionId())) {
            throw new IllegalArgumentException("sessionId must match context sessionId");
        }
    }
}
