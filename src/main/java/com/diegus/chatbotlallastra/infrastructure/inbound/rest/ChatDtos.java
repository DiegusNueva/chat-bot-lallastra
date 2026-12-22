package com.diegus.chatbotlallastra.infrastructure.inbound.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ChatDtos {
    private ChatDtos() {
    }

    public record ChatRequest(
            @NotNull UUID sessionId,
            @NotBlank @Size(max = 4000) String message,
            @Pattern(regexp = "hotel-rural|apartamentos") String accommodation,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<@Min(0) Integer> childrenAges) {
    }

    public record ChatResponse(
            String answer,
            List<SourceDto> sources,
            boolean grounded,
            boolean fallback,
            boolean confirmationRequired,
            PrivacyNotice privacyNotice) {
        public ChatResponse {
            sources = List.copyOf(sources);
        }
    }

    public record SourceDto(String type, String label, String reference) {
    }

    public record PrivacyNotice(String text, String version, String url) {
    }
}
