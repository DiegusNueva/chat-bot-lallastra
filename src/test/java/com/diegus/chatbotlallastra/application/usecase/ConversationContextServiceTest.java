package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.ConversationSession;
import com.diegus.chatbotlallastra.domain.model.GuestIntent;
import com.diegus.chatbotlallastra.domain.model.LanguageCode;
import com.diegus.chatbotlallastra.domain.model.SessionRetentionPolicy;
import com.diegus.chatbotlallastra.domain.port.out.ConversationHistoryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ConversationContextServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");
    private ConversationHistoryPort history;
    private ConversationContextService service;

    @BeforeEach
    void setUp() {
        history = mock(ConversationHistoryPort.class);
        service = new ConversationContextService(
                history, SessionRetentionPolicy.fixed(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void reusesMissingStayFieldsAndRefreshesSlidingExpiryOnEveryTurn() {
        UUID id = UUID.randomUUID();
        ConversationSession previous = session(id, AccommodationId.APARTAMENTOS,
                LocalDate.parse("2027-07-10"), LocalDate.parse("2027-07-12"), 2, List.of(6), NOW.minusSeconds(30));
        when(history.findActive(id)).thenReturn(Optional.of(previous));

        ConversationSession updated = service.updateContext(id, intent(GuestIntent.Type.AVAILABILITY),
                null, null, null, null, List.of(), java.util.Locale.ENGLISH);

        assertThat(updated.accommodation()).isEqualTo(AccommodationId.APARTAMENTOS);
        assertThat(updated.arrivalDate()).isEqualTo(previous.arrivalDate());
        assertThat(updated.departureDate()).isEqualTo(previous.departureDate());
        assertThat(updated.adults()).isEqualTo(2);
        assertThat(updated.childrenAges()).containsExactly(6);
        assertThat(updated.lastActivityAt()).isEqualTo(NOW);
        assertThat(updated.expiresAt()).isEqualTo(NOW.plusSeconds(30L * 24 * 60 * 60));
        verify(history).save(updated);
    }

    @Test
    void changedPropertyOrTopicClearsIncompatibleStayContext() {
        UUID id = UUID.randomUUID();
        when(history.findActive(id)).thenReturn(Optional.of(session(id, AccommodationId.HOTEL_RURAL,
                LocalDate.parse("2027-07-10"), LocalDate.parse("2027-07-12"), 2, List.of(6), NOW)));

        ConversationSession changedProperty = service.updateContext(id, intent(GuestIntent.Type.AVAILABILITY),
                AccommodationId.APARTAMENTOS, null, null, null, List.of(), java.util.Locale.ENGLISH);
        assertThat(changedProperty.accommodation()).isEqualTo(AccommodationId.APARTAMENTOS);
        assertThat(changedProperty.arrivalDate()).isNull();
        assertThat(changedProperty.adults()).isNull();

        when(history.findActive(id)).thenReturn(Optional.of(session(id, AccommodationId.HOTEL_RURAL,
                LocalDate.parse("2027-07-10"), LocalDate.parse("2027-07-12"), 2, List.of(6), NOW)));
        ConversationSession changedTopic = service.updateContext(id, intent(GuestIntent.Type.INFORMATION),
                null, null, null, null, List.of(), java.util.Locale.ENGLISH);
        assertThat(changedTopic.accommodation()).isEqualTo(AccommodationId.HOTEL_RURAL);
        assertThat(changedTopic.arrivalDate()).isNull();
        assertThat(changedTopic.adults()).isNull();
    }

    @Test
    void expiredSessionIdStartsWithEmptyContextRatherThanRestoringPreviousStay() {
        UUID id = UUID.randomUUID();
        when(history.findActive(id)).thenReturn(Optional.empty());

        ConversationSession fresh = service.updateContext(id, intent(GuestIntent.Type.INFORMATION),
                null, null, null, null, List.of(), java.util.Locale.ENGLISH);

        assertThat(fresh.accommodation()).isNull();
        assertThat(fresh.arrivalDate()).isNull();
        assertThat(fresh.adults()).isNull();
        assertThat(fresh.childrenAges()).isEmpty();
        verify(history).save(fresh);
    }

    @Test
    void retainsDatesAndOccupancyForDatedInformationQuestions() {
        UUID id = UUID.randomUUID();
        GuestIntent intent = new GuestIntent(
                GuestIntent.Type.INFORMATION,
                AccommodationId.APARTAMENTOS,
                LocalDate.of(2027, 8, 10),
                LocalDate.of(2027, 8, 24),
                null,
                List.of(),
                true);

        ConversationSession updated = service.updateContext(
                id, intent, null, null, null, null, List.of(), java.util.Locale.ENGLISH);

        assertThat(updated.accommodation()).isEqualTo(AccommodationId.APARTAMENTOS);
        assertThat(updated.arrivalDate()).isEqualTo(LocalDate.of(2027, 8, 10));
        assertThat(updated.departureDate()).isEqualTo(LocalDate.of(2027, 8, 24));
        assertThat(updated.extraBed()).isTrue();
    }

    private GuestIntent intent(GuestIntent.Type type) {
        return new GuestIntent(type, null, null, null, null, List.of());
    }

    private ConversationSession session(
            UUID id, AccommodationId accommodation, LocalDate from, LocalDate to,
            Integer adults, List<Integer> children, Instant activity) {
        return new ConversationSession(id, accommodation, from, to, adults, children, LanguageCode.EN,
                activity, activity, SessionRetentionPolicy.fixed().expirationFrom(activity));
    }
}
