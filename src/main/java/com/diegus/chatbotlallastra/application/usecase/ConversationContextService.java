package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.ConversationSession;
import com.diegus.chatbotlallastra.domain.model.GuestIntent;
import com.diegus.chatbotlallastra.domain.model.LanguageCode;
import com.diegus.chatbotlallastra.domain.model.SessionRetentionPolicy;
import com.diegus.chatbotlallastra.domain.port.out.ConversationHistoryPort;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public final class ConversationContextService {
    private final ConversationHistoryPort conversationHistory;
    private final SessionRetentionPolicy retentionPolicy;
    private final Clock clock;

    public ConversationContextService(
            ConversationHistoryPort conversationHistory,
            SessionRetentionPolicy retentionPolicy,
            Clock clock) {
        this.conversationHistory = Objects.requireNonNull(conversationHistory);
        this.retentionPolicy = Objects.requireNonNull(retentionPolicy);
        this.clock = Objects.requireNonNull(clock);
    }

    public ConversationSession updateContext(
            UUID sessionId,
            GuestIntent intent,
            AccommodationId requestedAccommodation,
            LocalDate requestedCheckIn,
            LocalDate requestedCheckOut,
            Integer requestedAdults,
            List<Integer> requestedChildrenAges,
            Locale language) {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(intent, "intent must not be null");
        Objects.requireNonNull(language, "language must not be null");

        ConversationSession previous = conversationHistory.findActive(sessionId).orElse(null);
        Instant now = clock.instant();
        AccommodationId accommodation = firstNonNull(
                requestedAccommodation, intent.accommodation(), previous == null ? null : previous.accommodation());
        boolean propertyChanged = previous != null && accommodation != previous.accommodation();
        boolean availabilityTurn = intent.type() == GuestIntent.Type.AVAILABILITY
                || intent.type() == GuestIntent.Type.MIXED;
        boolean datedInformationTurn = intent.type() == GuestIntent.Type.INFORMATION
                && (requestedCheckIn != null || requestedCheckOut != null
                || intent.checkIn() != null || intent.checkOut() != null
                || requestedAdults != null || intent.adults() != null
                || (requestedChildrenAges != null && !requestedChildrenAges.isEmpty())
                || !intent.childrenAges().isEmpty()
                || intent.extraBed() != null);
        LocalDate checkIn = null;
        LocalDate checkOut = null;
        Integer adults = null;
        List<Integer> childrenAges = List.of();
        boolean extraBed = false;

        if (availabilityTurn || datedInformationTurn) {
            LocalDate candidateCheckIn = firstNonNull(requestedCheckIn, intent.checkIn(),
                    propertyChanged || previous == null ? null : previous.arrivalDate());
            LocalDate candidateCheckOut = firstNonNull(requestedCheckOut, intent.checkOut(),
                    propertyChanged || previous == null ? null : previous.departureDate());
            if (candidateCheckIn != null && candidateCheckOut != null
                    && candidateCheckOut.isAfter(candidateCheckIn)) {
                checkIn = candidateCheckIn;
                checkOut = candidateCheckOut;
            }
            adults = firstNonNull(requestedAdults, intent.adults(),
                    propertyChanged || previous == null ? null : previous.adults());
            if (requestedChildrenAges != null && !requestedChildrenAges.isEmpty()) {
                childrenAges = requestedChildrenAges.stream().allMatch(age -> age != null && age >= 0)
                        ? List.copyOf(requestedChildrenAges) : List.of();
            } else {
                childrenAges = !intent.childrenAges().isEmpty()
                        ? intent.childrenAges()
                        : propertyChanged || previous == null ? List.of() : previous.childrenAges();
            }
            extraBed = intent.extraBed() != null
                    ? intent.extraBed()
                    : previous != null && !propertyChanged && previous.extraBed();
        }

        LanguageCode languageCode = "es".equalsIgnoreCase(language.getLanguage())
                ? LanguageCode.ES : LanguageCode.EN;
        Instant createdAt = previous == null ? now : previous.createdAt();
        ConversationSession updated = new ConversationSession(
                sessionId, accommodation, checkIn, checkOut, adults, childrenAges, extraBed,
                languageCode, createdAt, now, retentionPolicy.expirationFrom(now));
        conversationHistory.save(updated);
        return updated;
    }

    @SafeVarargs
    private static <T> T firstNonNull(T... values) {
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }
}
