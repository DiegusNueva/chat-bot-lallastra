package com.diegus.chatbotlallastra.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConversationSessionTest {

    private static final Instant CREATED_AT = Instant.parse("2026-03-01T12:00:00Z");

    @Test
    void acceptsMinimalContextAndCopiesChildrenAgesImmutably() {
        List<Integer> ages = new java.util.ArrayList<>(List.of(4, 8));
        ConversationSession session = new ConversationSession(
                UUID.randomUUID(),
                null,
                null,
                null,
                null,
                ages,
                LanguageCode.EN,
                CREATED_AT,
                CREATED_AT,
                CREATED_AT.plusSeconds(30L * 24 * 60 * 60));

        ages.add(12);

        assertThat(session.accommodation()).isNull();
        assertThat(session.childrenAges()).containsExactly(4, 8);
        assertThatThrownBy(() -> session.childrenAges().add(12))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsInvalidDateRangeAndNonPositiveAdults() {
        assertThatThrownBy(() -> new ConversationSession(
                UUID.randomUUID(),
                AccommodationId.HOTEL_RURAL,
                LocalDate.parse("2026-07-12"),
                LocalDate.parse("2026-07-12"),
                2,
                List.of(),
                LanguageCode.ES,
                CREATED_AT,
                CREATED_AT,
                SessionRetentionPolicy.fixed().expirationFrom(CREATED_AT)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new ConversationSession(
                UUID.randomUUID(),
                null,
                null,
                null,
                0,
                List.of(),
                LanguageCode.ES,
                CREATED_AT,
                CREATED_AT,
                SessionRetentionPolicy.fixed().expirationFrom(CREATED_AT)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNegativeChildrenAges() {
        assertThatThrownBy(() -> new ConversationSession(
                UUID.randomUUID(),
                null,
                null,
                null,
                null,
                List.of(-1),
                LanguageCode.ES,
                CREATED_AT,
                CREATED_AT,
                SessionRetentionPolicy.fixed().expirationFrom(CREATED_AT)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void updatesRelevantStayContextAndRenewsSlidingExpiry() {
        ConversationSession initial = new ConversationSession(
                UUID.randomUUID(),
                null,
                null,
                null,
                null,
                List.of(),
                LanguageCode.EN,
                CREATED_AT,
                CREATED_AT,
                SessionRetentionPolicy.fixed().expirationFrom(CREATED_AT));
        Instant nextActivity = CREATED_AT.plusSeconds(60);

        ConversationSession updated = initial.withRelevantContext(
                AccommodationId.APARTAMENTOS,
                LocalDate.parse("2026-07-12"),
                LocalDate.parse("2026-07-15"),
                2,
                List.of(4, 8),
                LanguageCode.ES,
                nextActivity,
                SessionRetentionPolicy.fixed());

        assertThat(updated.sessionId()).isEqualTo(initial.sessionId());
        assertThat(updated.createdAt()).isEqualTo(CREATED_AT);
        assertThat(updated.accommodation()).isEqualTo(AccommodationId.APARTAMENTOS);
        assertThat(updated.arrivalDate()).isEqualTo(LocalDate.parse("2026-07-12"));
        assertThat(updated.departureDate()).isEqualTo(LocalDate.parse("2026-07-15"));
        assertThat(updated.adults()).isEqualTo(2);
        assertThat(updated.childrenAges()).containsExactly(4, 8);
        assertThat(updated.language()).isEqualTo(LanguageCode.ES);
        assertThat(updated.lastActivityAt()).isEqualTo(nextActivity);
        assertThat(updated.expiresAt())
                .isEqualTo(SessionRetentionPolicy.fixed().expirationFrom(nextActivity));
    }
}
