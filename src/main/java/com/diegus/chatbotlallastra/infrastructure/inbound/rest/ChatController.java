package com.diegus.chatbotlallastra.infrastructure.inbound.rest;

import com.diegus.chatbotlallastra.application.usecase.ChatOrchestrationUseCase;
import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/v1/chat")
public final class ChatController {
    private final ChatOrchestrationUseCase orchestrationUseCase;
    private final AssistantProperties properties;

    public ChatController(ChatOrchestrationUseCase orchestrationUseCase, AssistantProperties properties) {
        this.orchestrationUseCase = orchestrationUseCase;
        this.properties = properties;
    }

    @PostMapping
    public ChatDtos.ChatResponse send(@Valid @RequestBody ChatDtos.ChatRequest request, Locale locale) {
        AccommodationId accommodation = toAccommodation(request.accommodation());
        GuestReply reply = orchestrationUseCase.answer(request.sessionId(), request.message(), accommodation, request.checkIn(),
                request.checkOut(), request.adults(), request.childrenAges(), supportedLocale(locale));
        List<ChatDtos.SourceDto> sources = reply.sources().stream().map(this::toSourceDto).toList();
        AssistantProperties.PrivacyNotice notice = properties.privacyNotice();
        return new ChatDtos.ChatResponse(reply.answer(), sources, reply.grounded(), reply.fallback(),
                reply.confirmationRequired(),
                new ChatDtos.PrivacyNotice(notice.text(), notice.version(), notice.url()));
    }

    private AccommodationId toAccommodation(String accommodation) {
        if (accommodation == null) {
            return null;
        }
        return switch (accommodation) {
            case "hotel-rural" -> AccommodationId.HOTEL_RURAL;
            case "apartamentos" -> AccommodationId.APARTAMENTOS;
            default -> throw new IllegalArgumentException("Unsupported accommodation");
        };
    }

    private Locale supportedLocale(Locale locale) {
        return locale != null && "es".equalsIgnoreCase(locale.getLanguage())
                ? Locale.forLanguageTag("es")
                : Locale.ENGLISH;
    }

    private ChatDtos.SourceDto toSourceDto(SourceAttribution source) {
        return new ChatDtos.SourceDto(sourceTypeName(source.type()), source.label(), source.reference());
    }

    private String sourceTypeName(SourceType sourceType) {
        return switch (sourceType) {
            case WEB -> "web";
            case PROPERTY_CATALOG -> "property-catalog";
            case MISTER_PLAN -> "mister-plan";
            case BOOKING_OFFICIAL, BOOKING_APIFY -> "booking";
            case FALLBACK -> "fallback";
        };
    }
}
