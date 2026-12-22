package com.diegus.chatbotlallastra.infrastructure.inbound.rest;

import com.diegus.chatbotlallastra.application.usecase.AnswerKnowledgeQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.AnswerMixedQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.ChatOrchestrationUseCase;
import com.diegus.chatbotlallastra.application.usecase.CheckAvailabilityUseCase;
import com.diegus.chatbotlallastra.application.usecase.ContactFallbackService;
import com.diegus.chatbotlallastra.application.usecase.ConversationContextService;
import com.diegus.chatbotlallastra.application.usecase.LocalizedGuestReplyService;
import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.AvailabilityQuery;
import com.diegus.chatbotlallastra.domain.model.AvailabilityResult;
import com.diegus.chatbotlallastra.domain.model.GuestIntent;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.model.SessionRetentionPolicy;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityPort;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.domain.port.out.ConversationHistoryPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import com.diegus.chatbotlallastra.infrastructure.outbound.persistence.ConversationHistoryAdapter;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@Testcontainers(disabledWithoutDocker = true)
class ConversationContextIntegrationTest {
    private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");

    @Container
    private static final PostgreSQLContainer postgres = new PostgreSQLContainer("pgvector/pgvector:pg17");

    private static JdbcTemplate jdbcTemplate;
    private MutableClock clock;
    private ConversationHistoryPort history;
    private ConversationContextService contextService;
    private ChatOrchestrationUseCase orchestration;
    private AvailabilityPort misterPlan;
    private AtomicReference<AvailabilityQuery> lastAvailabilityQuery;

    @BeforeAll
    static void migrateSchema() {
        jdbcTemplate = new JdbcTemplate(new DriverManagerDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword()));
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("TRUNCATE TABLE session_audit, conversation_session CASCADE");
        clock = new MutableClock(NOW);
        history = new ConversationHistoryAdapter(jdbcTemplate, SessionRetentionPolicy.fixed(), clock);
        contextService = new ConversationContextService(history, SessionRetentionPolicy.fixed(), clock);

        misterPlan = mock(AvailabilityPort.class);
        when(misterPlan.source()).thenReturn(SourceType.MISTER_PLAN);
        when(misterPlan.enabled()).thenReturn(true);
        lastAvailabilityQuery = new AtomicReference<>();
        when(misterPlan.checkAvailability(any())).thenAnswer(invocation -> {
            AvailabilityQuery query = invocation.getArgument(0);
            lastAvailabilityQuery.set(query);
            return new AvailabilityResult(SourceType.MISTER_PLAN, true, List.of(),
                    clock.instant(), true);
        });

        KnowledgeSearchPort knowledgeSearch = mock(KnowledgeSearchPort.class);
        when(knowledgeSearch.search(anyString(), any())).thenAnswer(invocation -> List.of(
                new KnowledgeDocument("breakfast", invocation.getArgument(1),
                        "Breakfast is served from 8 to 10.",
                        new SourceAttribution(SourceType.WEB, "Official website",
                                "https://hotel.example.test/breakfast"))));
        ChatModelPort chatModel = mock(ChatModelPort.class);
        when(chatModel.generate(anyString(), any(), any())).thenReturn("Breakfast is served from 8 to 10.");
        ContactFallbackService fallback = new ContactFallbackService(() -> List.of());
        AnswerKnowledgeQuestionUseCase knowledge =
                new AnswerKnowledgeQuestionUseCase(knowledgeSearch, chatModel, fallback);
        CheckAvailabilityUseCase availability = new CheckAvailabilityUseCase(
                misterPlan, List.of(), "OFFICIAL", fallback, (primary, primaryStatus, source, status) -> { },
                Duration.ofSeconds(2));
        AnswerMixedQuestionUseCase mixed =
                new AnswerMixedQuestionUseCase(knowledge, availability, new LocalizedGuestReplyService());
        orchestration = new ChatOrchestrationUseCase(
                (message, language) -> message.contains("breakfast")
                        ? message.contains("availability")
                                ? intent(GuestIntent.Type.MIXED)
                                : intent(GuestIntent.Type.INFORMATION)
                        : intent(GuestIntent.Type.AVAILABILITY),
                contextService, knowledge, availability, mixed);
    }

    @Test
    void persistsAndReusesStayContextThenInvalidatesOnTopicChangeWithoutCrossSessionLeakage() {
        UUID sessionId = UUID.randomUUID();
        LocalDate checkIn = LocalDate.parse("2027-07-10");
        LocalDate checkOut = LocalDate.parse("2027-07-12");
        orchestration.answer(sessionId, "check availability", AccommodationId.APARTAMENTOS,
                checkIn, checkOut, 2, List.of(7), Locale.ENGLISH);

        ConversationHistoryPort restartedHistory =
                new ConversationHistoryAdapter(jdbcTemplate, SessionRetentionPolicy.fixed(), clock);
        ConversationContextService restartedContextService =
                new ConversationContextService(restartedHistory, SessionRetentionPolicy.fixed(), clock);
        orchestration = new ChatOrchestrationUseCase(
                (message, language) -> message.contains("breakfast")
                        ? message.contains("availability")
                                ? intent(GuestIntent.Type.MIXED)
                                : intent(GuestIntent.Type.INFORMATION)
                        : intent(GuestIntent.Type.AVAILABILITY),
                restartedContextService,
                new AnswerKnowledgeQuestionUseCase(
                        mock(KnowledgeSearchPort.class), mock(ChatModelPort.class),
                        new ContactFallbackService(() -> List.of())),
                new CheckAvailabilityUseCase(
                        misterPlan, List.of(), "OFFICIAL", new ContactFallbackService(() -> List.of()),
                        (primary, primaryStatus, source, status) -> { }, Duration.ofSeconds(2)),
                mixedUseCaseForIntegration());
        orchestration.answer(sessionId, "check availability again", null,
                null, null, null, List.of(), Locale.ENGLISH);
        assertThat(lastAvailabilityQuery.get().accommodationType()).isEqualTo(AccommodationId.APARTAMENTOS);
        assertThat(lastAvailabilityQuery.get().checkIn()).isEqualTo(checkIn);
        assertThat(lastAvailabilityQuery.get().checkOut()).isEqualTo(checkOut);
        assertThat(lastAvailabilityQuery.get().adults()).isEqualTo(2);
        assertThat(lastAvailabilityQuery.get().childrenAges()).containsExactly(7);
        assertThat(history.findActive(sessionId)).isPresent()
                .get().extracting(session -> session.expiresAt())
                .isEqualTo(clock.instant().plus(Duration.ofDays(30)));

        var mixedReply = orchestration.answer(sessionId, "breakfast and availability", null,
                null, null, null, List.of(), Locale.ENGLISH);
        assertThat(mixedReply.sources()).extracting(source -> source.type())
                .containsExactly(SourceType.WEB, SourceType.MISTER_PLAN);

        orchestration.answer(sessionId, "breakfast", null, null, null, null, List.of(), Locale.ENGLISH);
        assertThat(history.findActive(sessionId)).isPresent().get()
                .satisfies(session -> {
                    assertThat(session.accommodation()).isEqualTo(AccommodationId.APARTAMENTOS);
                    assertThat(session.arrivalDate()).isNull();
                    assertThat(session.adults()).isNull();
                    assertThat(session.childrenAges()).isEmpty();
                });

        UUID otherSession = UUID.randomUUID();
        var isolatedReply = orchestration.answer(otherSession, "check availability", null,
                null, null, null, List.of(), Locale.ENGLISH);
        assertThat(isolatedReply.answer()).containsIgnoringCase("check-in");
        assertThat(lastAvailabilityQuery.get().checkIn()).isEqualTo(checkIn);
        assertThat(history.findActive(otherSession)).isPresent().get()
                .satisfies(session -> {
                    assertThat(session.accommodation()).isNull();
                    assertThat(session.arrivalDate()).isNull();
                    assertThat(session.adults()).isNull();
                });
    }

    private AnswerMixedQuestionUseCase mixedUseCaseForIntegration() {
        AnswerKnowledgeQuestionUseCase knowledge = new AnswerKnowledgeQuestionUseCase(
                (query, accommodation) -> List.of(new KnowledgeDocument("breakfast", accommodation,
                        "Breakfast is served.", new SourceAttribution(SourceType.WEB, "Official website",
                        "https://hotel.example.test/breakfast"))),
                (question, evidence, language) -> "Breakfast is served.",
                new ContactFallbackService(() -> List.of()));
        CheckAvailabilityUseCase availability = new CheckAvailabilityUseCase(
                misterPlan, List.of(), "OFFICIAL", new ContactFallbackService(() -> List.of()),
                (primary, primaryStatus, source, status) -> { }, Duration.ofSeconds(2));
        return new AnswerMixedQuestionUseCase(knowledge, availability, new LocalizedGuestReplyService());
    }

    private static GuestIntent intent(GuestIntent.Type type) {
        return new GuestIntent(type, null, null, null, null, List.of());
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant current) {
            this.current = current;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
