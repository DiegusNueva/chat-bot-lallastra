package com.diegus.chatbotlallastra.evaluation;

import com.diegus.chatbotlallastra.application.usecase.AnswerKnowledgeQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.AnswerMixedQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.ChatOrchestrationUseCase;
import com.diegus.chatbotlallastra.application.usecase.CheckAvailabilityUseCase;
import com.diegus.chatbotlallastra.application.usecase.ContactFallbackService;
import com.diegus.chatbotlallastra.application.usecase.ConversationContextService;
import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.ContactChannel;
import com.diegus.chatbotlallastra.domain.model.ContactOption;
import com.diegus.chatbotlallastra.domain.model.ConversationSession;
import com.diegus.chatbotlallastra.domain.model.GuestIntent;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.LanguageCode;
import com.diegus.chatbotlallastra.domain.model.SessionAuditRecord;
import com.diegus.chatbotlallastra.domain.model.SessionRetentionPolicy;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.ConversationHistoryPort;
import com.diegus.chatbotlallastra.domain.port.out.IntentClassificationPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConversationContextEvaluationTest {
    private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");
    private static final LocalDate CHECK_IN = LocalDate.parse("2027-07-10");
    private static final LocalDate CHECK_OUT = LocalDate.parse("2027-07-14");

    @Test
    void retainsStayDetailsAcrossThreeTurnsThenUsesContactsInsteadOfAnotherClarification() {
        InMemoryHistory history = new InMemoryHistory();
        ConversationContextService contextService = new ConversationContextService(
                history, SessionRetentionPolicy.fixed(), Clock.fixed(NOW, ZoneOffset.UTC));
        CheckAvailabilityUseCase availability = mock(CheckAvailabilityUseCase.class);
        GuestReply available = new GuestReply("Availability needs confirmation.",
                List.of(new SourceAttribution(SourceType.MISTER_PLAN, "Mister Plan", null)),
                true, false);
        when(availability.checkAvailability(any(), any(), any(), any(), anyList(), any()))
                .thenReturn(available);

        List<ContactOption> contacts = List.of(
                new ContactOption(ContactChannel.PHONE, "TEST_PHONE"),
                new ContactOption(ContactChannel.WHATSAPP, "TEST_WHATSAPP"),
                new ContactOption(ContactChannel.EMAIL, "TEST_EMAIL"));
        ContactFallbackService fallback = new ContactFallbackService(() -> contacts);
        AnswerKnowledgeQuestionUseCase knowledge = new AnswerKnowledgeQuestionUseCase(
                (question, accommodation) -> List.of(),
                mock(com.diegus.chatbotlallastra.domain.port.out.ChatModelPort.class),
                fallback);
        AtomicInteger turn = new AtomicInteger();
        IntentClassificationPort classifier = (message, language) -> {
            if (turn.getAndIncrement() < 3) {
                return new GuestIntent(GuestIntent.Type.AVAILABILITY, null, null, null, null, List.of());
            }
            return new GuestIntent(GuestIntent.Type.INFORMATION, null, null, null, null, List.of());
        };
        ChatOrchestrationUseCase orchestration = new ChatOrchestrationUseCase(
                classifier, contextService, knowledge, availability, mock(AnswerMixedQuestionUseCase.class));
        UUID sessionId = UUID.randomUUID();

        for (int index = 0; index < 3; index++) {
            GuestReply reply = orchestration.answer(sessionId, "check my stay", index == 0
                            ? AccommodationId.APARTAMENTOS : null,
                    index == 0 ? CHECK_IN : null,
                    index == 0 ? CHECK_OUT : null,
                    index == 0 ? 2 : null,
                    index == 0 ? List.of(7, 12) : List.of(),
                    Locale.ENGLISH);
            assertThat(reply).isEqualTo(available);
        }

        ConversationSession retained = history.findActive(sessionId).orElseThrow();
        assertThat(retained.accommodation()).isEqualTo(AccommodationId.APARTAMENTOS);
        assertThat(retained.arrivalDate()).isEqualTo(CHECK_IN);
        assertThat(retained.departureDate()).isEqualTo(CHECK_OUT);
        assertThat(retained.adults()).isEqualTo(2);
        assertThat(retained.childrenAges()).containsExactly(7, 12);
        assertThat(retained.language()).isEqualTo(LanguageCode.EN);

        GuestReply fourthReply = orchestration.answer(sessionId, "I still need help with the stay",
                null, null, null, null, List.of(), Locale.ENGLISH);

        assertThat(fourthReply.answer())
                .contains("phone: TEST_PHONE; WhatsApp: TEST_WHATSAPP; email: TEST_EMAIL")
                .doesNotContain("?");
        assertThat(fourthReply.grounded()).isFalse();
        assertThat(fourthReply.fallback()).isTrue();
        assertThat(fourthReply.sources()).extracting(SourceAttribution::type)
                .containsExactly(SourceType.FALLBACK);
        verify(availability, org.mockito.Mockito.times(3))
                .checkAvailability(any(), any(), any(), any(), anyList(), any());
    }

    private static final class InMemoryHistory implements ConversationHistoryPort {
        private final Map<UUID, ConversationSession> sessions = new ConcurrentHashMap<>();

        @Override
        public Optional<ConversationSession> findActive(UUID sessionId) {
            return Optional.ofNullable(sessions.get(sessionId));
        }

        @Override
        public void save(ConversationSession session) {
            sessions.put(session.sessionId(), session);
        }

        @Override
        public void recordAudit(SessionAuditRecord auditRecord) {
        }

        @Override
        public int deleteExpiredSessions() {
            return 0;
        }
    }
}
