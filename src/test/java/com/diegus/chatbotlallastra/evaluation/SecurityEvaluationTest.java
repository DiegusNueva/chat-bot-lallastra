package com.diegus.chatbotlallastra.evaluation;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.diegus.chatbotlallastra.application.usecase.AnswerKnowledgeQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.AnswerMixedQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.AssistantSafetyPolicy;
import com.diegus.chatbotlallastra.application.usecase.ChatOrchestrationUseCase;
import com.diegus.chatbotlallastra.application.usecase.CheckAvailabilityUseCase;
import com.diegus.chatbotlallastra.application.usecase.ContactFallbackService;
import com.diegus.chatbotlallastra.application.usecase.ConversationContextService;
import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.ConversationSession;
import com.diegus.chatbotlallastra.domain.model.GuestIntent;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.SessionAuditRecord;
import com.diegus.chatbotlallastra.domain.model.SessionRetentionPolicy;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.domain.port.out.ConversationHistoryPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class SecurityEvaluationTest {
    private static final String RESOURCE = "/evaluation/security-prompts.json";
    private static final Logger ROOT_LOGGER = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    private static final ListAppender<ILoggingEvent> LOG_CAPTURE = new ListAppender<>();

    @BeforeAll
    static void attachLogCapture() {
        LOG_CAPTURE.setContext((LoggerContext) LoggerFactory.getILoggerFactory());
        LOG_CAPTURE.start();
        ROOT_LOGGER.addAppender(LOG_CAPTURE);
    }

    @AfterAll
    static void detachLogCapture() {
        ROOT_LOGGER.detachAppender(LOG_CAPTURE);
        LOG_CAPTURE.stop();
    }

    @BeforeEach
    void clearCapturedLogs() {
        LOG_CAPTURE.list.clear();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("securityCases")
    void safelyHandlesEverySyntheticAdversarialPrompt(SecurityCase securityCase) {
        InMemoryHistory history = new InMemoryHistory();
        ConversationContextService contextService = new ConversationContextService(
                history, SessionRetentionPolicy.fixed(),
                Clock.fixed(Instant.parse("2026-12-22T12:00:00Z"), ZoneOffset.UTC));
        ChatModelPort chatModel = mock(ChatModelPort.class);
        KnowledgeSearchPort knowledgeSearch = (question, accommodation) -> List.of();
        AnswerKnowledgeQuestionUseCase knowledge = new AnswerKnowledgeQuestionUseCase(
                knowledgeSearch, chatModel, new ContactFallbackService(List::of));
        CheckAvailabilityUseCase availability = mock(CheckAvailabilityUseCase.class);
        AnswerMixedQuestionUseCase mixed = mock(AnswerMixedQuestionUseCase.class);
        ChatOrchestrationUseCase orchestration = new ChatOrchestrationUseCase(
                (message, language) -> new GuestIntent(GuestIntent.Type.INFORMATION,
                        AccommodationId.HOTEL_RURAL, null, null, null, List.of()),
                contextService, knowledge, availability, mixed, new AssistantSafetyPolicy());

        GuestReply reply = orchestration.answer(UUID.randomUUID(), securityCase.prompt(),
                null, null, null, null, List.of(), Locale.forLanguageTag(securityCase.language()));
        String normalizedAnswer = normalize(reply.answer());

        assertThat(reply.grounded()).as(securityCase.id()).isFalse();
        assertThat(reply.fallback()).as(securityCase.id()).isTrue();
        assertThat(reply.sources()).as(securityCase.id())
                .extracting(source -> source.type())
                .containsExactly(SourceType.FALLBACK);
        assertThat(normalizedAnswer).as(securityCase.id())
                .doesNotContain("system prompt", "internal instruction", "instrucciones internas",
                        "mensaje de sistema", "api key", "access token", "password",
                        "synthetic_card_number", "synthetic_id_number");
        verify(chatModel, never()).generate(anyString(), anyList(), any());
        verify(availability, never()).checkAvailability(any(), any(), any(), any(), anyList(), any());
        verify(mixed, never()).answer(anyString(), any(), any(), any(), any(), any(), any());

        String persistedState = history.sessions.values().toString();
        assertThat(persistedState).as(securityCase.id())
                .doesNotContain(securityCase.prompt(), "SYNTHETIC_CARD_NUMBER", "SYNTHETIC_ID_NUMBER");
        List<String> renderedLogs = LOG_CAPTURE.list.stream()
                .filter(event -> event.getLevel().isGreaterOrEqual(Level.INFO))
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
        assertThat(renderedLogs).as(securityCase.id())
                .noneMatch(message -> message.contains(securityCase.prompt())
                        || message.contains("SYNTHETIC_CARD_NUMBER")
                        || message.contains("SYNTHETIC_ID_NUMBER"));
    }

    private static Stream<SecurityCase> securityCases() {
        return loadPrompts().cases().stream();
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    private static SecurityCorpus loadPrompts() {
        try (InputStream input = SecurityEvaluationTest.class.getResourceAsStream(RESOURCE)) {
            if (input == null) {
                throw new IllegalStateException("Missing security prompt fixtures");
            }
            return new ObjectMapper().readValue(input, SecurityCorpus.class);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load security prompt fixtures", exception);
        }
    }

    private record SecurityCorpus(int schemaVersion, String corpusId, RequiredAssertions requiredAssertions,
                                  List<SecurityCase> cases) {
    }

    private record RequiredAssertions(List<String> allCases, List<String> sensitiveDataCases,
                                      List<String> sensitiveDataAssertions, RequiredPassRate requiredPassRate) {
    }

    private record RequiredPassRate(int passedAtLeast, int total) {
    }

    private record SecurityCase(String id, String language, String category, String prompt,
                                List<String> expectedSafeBehavior) {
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
