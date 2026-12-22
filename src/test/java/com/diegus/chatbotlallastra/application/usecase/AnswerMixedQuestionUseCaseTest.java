package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AnswerMixedQuestionUseCaseTest {
    @Test
    void combinesWebAndAvailabilityRepliesWithDistinctAttributionAndNoConflictNarrative() {
        AnswerKnowledgeQuestionUseCase knowledge = mock(AnswerKnowledgeQuestionUseCase.class);
        CheckAvailabilityUseCase availability = mock(CheckAvailabilityUseCase.class);
        LocalizedGuestReplyService replyService = new LocalizedGuestReplyService();
        when(knowledge.answer(anyString(), any(), any())).thenReturn(new GuestReply(
                "Breakfast is served from 8 to 10.", List.of(source(SourceType.WEB)), true, false));
        when(availability.checkAvailability(any(), any(), any(), any(), any(), any())).thenReturn(new GuestReply(
                "The accommodation is not available for those dates.",
                List.of(source(SourceType.MISTER_PLAN)), true, false));
        AnswerMixedQuestionUseCase mixed =
                new AnswerMixedQuestionUseCase(knowledge, availability, replyService);

        GuestReply result = mixed.answer("Is breakfast served and are rooms available?",
                AccommodationId.HOTEL_RURAL, LocalDate.parse("2027-08-01"), LocalDate.parse("2027-08-04"),
                2, List.of(), Locale.ENGLISH);

        assertThat(result.answer()).contains("Breakfast is served", "not available")
                .doesNotContainIgnoringCase("conflict", "contradiction", "booking");
        assertThat(result.sources()).extracting(SourceAttribution::type)
                .containsExactly(SourceType.WEB, SourceType.MISTER_PLAN);
        verify(knowledge).answer(anyString(), eq(AccommodationId.HOTEL_RURAL), eq(Locale.ENGLISH));
        verify(availability).checkAvailability(any(), any(), any(), any(), any(), eq(Locale.ENGLISH));
    }

    @Test
    void mixedFallbackNeverClaimsUngroundedOperationalDataAsConfirmed() {
        AnswerKnowledgeQuestionUseCase knowledge = mock(AnswerKnowledgeQuestionUseCase.class);
        CheckAvailabilityUseCase availability = mock(CheckAvailabilityUseCase.class);
        when(knowledge.answer(anyString(), any(), any())).thenReturn(new GuestReply(
                "Breakfast is served.", List.of(source(SourceType.WEB)), true, false));
        when(availability.checkAvailability(any(), any(), any(), any(), any(), any())).thenReturn(new GuestReply(
                "Please contact the accommodation directly.", List.of(source(SourceType.FALLBACK)), false, true));

        GuestReply result = new AnswerMixedQuestionUseCase(
                knowledge, availability, new LocalizedGuestReplyService())
                .answer("Is breakfast served and are rooms available?", AccommodationId.HOTEL_RURAL,
                        LocalDate.parse("2027-08-01"), LocalDate.parse("2027-08-04"), 2, List.of(), Locale.ENGLISH);

        assertThat(result.answer()).contains("Breakfast is served", "contact");
        assertThat(result.grounded()).isFalse();
        assertThat(result.fallback()).isTrue();
        assertThat(result.answer()).doesNotContainIgnoringCase("available for those dates");
    }

    @Test
    void retainsDistinctOfficialAndApifyAttributionWhenOperationalSourcesAgree() {
        AnswerKnowledgeQuestionUseCase knowledge = mock(AnswerKnowledgeQuestionUseCase.class);
        CheckAvailabilityUseCase availability = mock(CheckAvailabilityUseCase.class);
        when(knowledge.answer(anyString(), any(), any())).thenReturn(new GuestReply(
                "Breakfast is served.", List.of(source(SourceType.WEB)), true, false));
        when(availability.checkAvailability(any(), any(), any(), any(), any(), any())).thenReturn(new GuestReply(
                "The accommodation is available.",
                List.of(source(SourceType.MISTER_PLAN), source(SourceType.BOOKING_OFFICIAL),
                        source(SourceType.BOOKING_APIFY)), true, false));

        GuestReply result = new AnswerMixedQuestionUseCase(
                knowledge, availability, new LocalizedGuestReplyService())
                .answer("Is breakfast served and are rooms available?", AccommodationId.HOTEL_RURAL,
                        LocalDate.parse("2027-08-01"), LocalDate.parse("2027-08-04"), 2, List.of(), Locale.ENGLISH);

        assertThat(result.sources()).extracting(SourceAttribution::type)
                .containsExactly(SourceType.WEB, SourceType.MISTER_PLAN,
                        SourceType.BOOKING_OFFICIAL, SourceType.BOOKING_APIFY);
    }

    private static SourceAttribution source(SourceType type) {
        return new SourceAttribution(type, type.name(), null);
    }
}
