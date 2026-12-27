package com.diegus.chatbotlallastra.infrastructure.outbound.llm;

import com.diegus.chatbotlallastra.application.usecase.AnswerKnowledgeQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.AnswerMixedQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.ChatOrchestrationUseCase;
import com.diegus.chatbotlallastra.application.usecase.CheckAvailabilityUseCase;
import com.diegus.chatbotlallastra.application.usecase.ContactFallbackService;
import com.diegus.chatbotlallastra.application.usecase.ConversationContextService;
import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.CatalogApartment;
import com.diegus.chatbotlallastra.domain.model.CatalogSeason;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.SeasonalApartmentRate;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.domain.port.out.ConversationHistoryPort;
import com.diegus.chatbotlallastra.domain.port.out.IntentClassificationPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import com.diegus.chatbotlallastra.domain.port.out.PropertyCatalogPort;
import com.diegus.chatbotlallastra.infrastructure.outbound.llm.SpringAiIntentClassificationAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GuestQuoteOrchestrationTest {
    @Test
    void exactNaturalLanguageStayRequestProducesTheFinalCatalogQuote() {
        String message = "Queremos ir a un apartamento mi mujer y yo del 3 de agosto al 17 "
                + "con una cama supletoria";
        ChatModelPort classifierModel = mock(ChatModelPort.class);
        IntentClassificationPort classifier = new SpringAiIntentClassificationAdapter(
                classifierModel,
                new ObjectMapper(),
                Duration.ofSeconds(1),
                Clock.fixed(Instant.parse("2026-12-27T12:00:00Z"), ZoneOffset.UTC));

        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findApartments(AccommodationId.APARTAMENTOS)).thenReturn(List.of(
                new CatalogApartment(
                        3,
                        "La Aldea",
                        4,
                        new BigDecimal("20.00"),
                        true,
                        List.of(new SeasonalApartmentRate(
                                CatalogSeason.ESPECIAL,
                                new BigDecimal("130.00"),
                                new BigDecimal("20.00"))))));
        when(catalog.findRooms(AccommodationId.HOTEL_RURAL)).thenReturn(List.of());
        when(catalog.findSeason(any())).thenReturn(Optional.of(CatalogSeason.ESPECIAL));

        ConversationHistoryPort history = mock(ConversationHistoryPort.class);
        when(history.findActive(any(UUID.class))).thenReturn(Optional.empty());
        ConversationContextService context = new ConversationContextService(
                history,
                com.diegus.chatbotlallastra.domain.model.SessionRetentionPolicy.fixed(),
                Clock.fixed(Instant.parse("2026-12-27T12:00:00Z"), ZoneOffset.UTC));
        ChatModelPort answerModel = mock(ChatModelPort.class);
        KnowledgeSearchPort knowledgeSearch = mock(KnowledgeSearchPort.class);
        AnswerKnowledgeQuestionUseCase knowledge = new AnswerKnowledgeQuestionUseCase(
                knowledgeSearch,
                answerModel,
                new ContactFallbackService(() -> List.of()),
                catalog);

        GuestReply reply = new ChatOrchestrationUseCase(
                classifier,
                context,
                knowledge,
                mock(CheckAvailabilityUseCase.class),
                mock(AnswerMixedQuestionUseCase.class))
                .answer(
                        UUID.randomUUID(),
                        message,
                        null,
                        null,
                        null,
                        null,
                        List.of(),
                        Locale.forLanguageTag("es"));

        assertThat(reply.answer()).contains(
                "14 noches",
                "130,00 €/noche",
                "Suplemento de cama supletoria",
                "Total sin IVA: 2.100,00 €",
                "IVA (10%): 210,00 €",
                "Precio final con IVA: 2.310,00 €");
        assertThat(reply.grounded()).isTrue();
        assertThat(reply.fallback()).isFalse();
        verifyNoInteractions(classifierModel, answerModel, knowledgeSearch);
    }
}
