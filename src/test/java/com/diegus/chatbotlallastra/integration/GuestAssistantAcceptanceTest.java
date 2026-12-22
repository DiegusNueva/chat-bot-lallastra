package com.diegus.chatbotlallastra.integration;

import com.diegus.chatbotlallastra.application.usecase.AnswerKnowledgeQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.AnswerMixedQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.AssistantSafetyPolicy;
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
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityDiscrepancyPort;
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityPort;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.domain.port.out.ContactOptionsPort;
import com.diegus.chatbotlallastra.domain.port.out.ConversationHistoryPort;
import com.diegus.chatbotlallastra.domain.port.out.IntentClassificationPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import com.diegus.chatbotlallastra.infrastructure.inbound.rest.ChatController;
import com.diegus.chatbotlallastra.infrastructure.observability.PrivacySafeLogger;
import com.diegus.chatbotlallastra.infrastructure.outbound.llm.SpringAiChatAdapter;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GuestAssistantAcceptanceTest {
    private static final String NOTICE = "Conservamos el estado mínimo necesario para mantener el contexto de "
            + "esta conversación durante 30 días desde tu última actividad. Después se elimina; si vuelves a usar "
            + "el mismo identificador de sesión, la conversación empieza sin el contexto anterior. We keep only the "
            + "minimum state needed for conversation context for 30 days after your last activity. It is then "
            + "deleted; if you reuse the same session ID, the conversation starts without its previous context.";
    private static final LocalDate CHECK_IN = LocalDate.of(2027, 6, 10);
    private static final LocalDate CHECK_OUT = LocalDate.of(2027, 6, 12);

    @Test
    void apiReturnsGroundedAnswerAndPrivacyNoticeUsingOnlyStubbedKnowledgeAndModelPorts() throws Exception {
        TestHarness harness = new TestHarness(GuestIntent.Type.INFORMATION, "OFFICIAL", Duration.ofSeconds(1));
        MockMvc api = harness.api();

        api.perform(post("/api/v1/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sessionId":"11111111-2222-4333-8444-555555555555",
                                 "message":"What facilities are available?",
                                 "accommodation":"hotel-rural"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grounded").value(true))
                .andExpect(jsonPath("$.fallback").value(false))
                .andExpect(jsonPath("$.sources[0].type").value("web"))
                .andExpect(jsonPath("$.privacyNotice.text").value(NOTICE))
                .andExpect(jsonPath("$.privacyNotice.version").value("v1"))
                .andExpect(jsonPath("$.privacyNotice.url").value("https://privacy.invalid/notice"));
        verify(harness.chatModel).generate(anyString(), any(), any(Locale.class));
    }

    @Test
    void unavailableKnowledgeAndMissingContactsReturnLocalizedSafeFallbackWithPrivacyNotice() throws Exception {
        TestHarness harness = new TestHarness(GuestIntent.Type.INFORMATION, "OFFICIAL", Duration.ofSeconds(1));
        when(harness.knowledge.search(anyString(), any())).thenReturn(List.of());

        harness.api().perform(post("/api/v1/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Accept-Language", "es")
                        .content("""
                                {"sessionId":"11111111-2222-4333-8444-555555555555",
                                 "message":"Tell me about the accommodation",
                                 "accommodation":"hotel-rural"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grounded").value(false))
                .andExpect(jsonPath("$.fallback").value(true))
                .andExpect(jsonPath("$.answer").value(
                        "No podemos confirmar la información ahora. Ponte en contacto directamente con el alojamiento."))
                .andExpect(jsonPath("$.privacyNotice.version").value("v1"));
    }

    @Test
    void bookingSelectionIsReadOnlyAndMisterPlanRemainsAuthoritativeOnConflictingResults() {
        TestHarness harness = new TestHarness(GuestIntent.Type.AVAILABILITY, "BOTH", Duration.ofSeconds(1));
        when(harness.misterPlan.enabled()).thenReturn(true);
        when(harness.misterPlan.checkAvailability(any())).thenReturn(result(SourceType.MISTER_PLAN, false));
        when(harness.officialBooking.enabled()).thenReturn(true);
        when(harness.officialBooking.checkAvailability(any())).thenReturn(result(SourceType.BOOKING_OFFICIAL, true));
        when(harness.apify.enabled()).thenReturn(true);
        when(harness.apify.checkAvailability(any())).thenReturn(result(SourceType.BOOKING_APIFY, true));

        var reply = harness.checkAvailability();

        assertThat(reply.answer()).contains("not available").doesNotContain("conflict");
        assertThat(reply.grounded()).isTrue();
        assertThat(reply.fallback()).isFalse();
        assertThat(reply.sources()).extracting(SourceAttribution::type)
                .containsExactly(SourceType.MISTER_PLAN);
        verify(harness.officialBooking).checkAvailability(any(AvailabilityQuery.class));
        verify(harness.apify).checkAvailability(any(AvailabilityQuery.class));
        verify(harness.discrepancies, times(2)).recordDiscrepancy(any(), anyBoolean(), any(), anyBoolean());
    }

    @Test
    void chatDeadlineCancelsSlowMisterPlanCallAndReturnsControlledFallback() throws Exception {
        TestHarness harness = new TestHarness(
                GuestIntent.Type.AVAILABILITY, "OFFICIAL", Duration.ofMillis(100));
        CountDownLatch callStarted = new CountDownLatch(1);
        CountDownLatch callCancelled = new CountDownLatch(1);
        AtomicBoolean interrupted = new AtomicBoolean();
        when(harness.misterPlan.enabled()).thenReturn(true);
        doAnswer(invocation -> {
            callStarted.countDown();
            try {
                new CountDownLatch(1).await();
                return result(SourceType.MISTER_PLAN, true);
            } catch (InterruptedException exception) {
                interrupted.set(true);
                callCancelled.countDown();
                Thread.currentThread().interrupt();
                throw new IllegalStateException("cancelled");
            }
        }).when(harness.misterPlan).checkAvailability(any(AvailabilityQuery.class));

        var reply = harness.checkAvailability();

        assertThat(callStarted.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(callCancelled.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(interrupted.get()).isTrue();
        assertThat(reply.grounded()).isFalse();
        assertThat(reply.fallback()).isTrue();
    }

    @Test
    void modelTimeoutFallsBackAndLogsOnlyAdapterAndReason() throws Exception {
        Logger logger = (Logger) LoggerFactory.getLogger(PrivacySafeLogger.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            CountDownLatch modelStarted = new CountDownLatch(1);
            CountDownLatch modelCancelled = new CountDownLatch(1);
            ChatModel model = mock(ChatModel.class);
            when(model.call(any(Prompt.class))).thenAnswer(invocation -> {
                modelStarted.countDown();
                try {
                    new CountDownLatch(1).await();
                    return null;
                } catch (InterruptedException exception) {
                    modelCancelled.countDown();
                    Thread.currentThread().interrupt();
                    throw exception;
                }
            });
            ContactFallbackService fallback = new ContactFallbackService(() -> List.of());
            KnowledgeSearchPort search = (query, accommodation) -> List.of(new KnowledgeDocument(
                    "fixture",
                    AccommodationId.HOTEL_RURAL,
                    "Safe fixture evidence",
                    new SourceAttribution(SourceType.WEB, "Official website", "https://source.invalid/fixture")));
            AnswerKnowledgeQuestionUseCase useCase = new AnswerKnowledgeQuestionUseCase(
                    search, new SpringAiChatAdapter(model, "ollama", Duration.ofMillis(80)), fallback);

            var reply = useCase.answer("Does the hotel have breakfast?", AccommodationId.HOTEL_RURAL, Locale.ENGLISH);

            assertThat(modelStarted.await(1, TimeUnit.SECONDS)).isTrue();
            assertThat(modelCancelled.await(1, TimeUnit.SECONDS)).isTrue();
            assertThat(reply.grounded()).isFalse();
            assertThat(reply.fallback()).isTrue();
            assertThat(reply.answer()).contains("contact the accommodation directly");
            ILoggingEvent event = appender.list.getFirst();
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getKeyValuePairs())
                    .extracting(pair -> pair.key + "=" + pair.value)
                    .containsExactlyInAnyOrder("adapter=language-model", "reason=timeout");
            assertThat(event.getFormattedMessage()).doesNotContain("breakfast", "fixture", "session", "token");
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    private static AvailabilityResult result(SourceType source, boolean available) {
        return new AvailabilityResult(source, available, List.of(), Instant.parse("2027-01-01T00:00:00Z"), true);
    }

    private static AssistantProperties properties() {
        return new AssistantProperties(
                4000,
                "",
                new AssistantProperties.Ai("ollama", "ollama"),
                new AssistantProperties.Timeouts(2000, 15000, 3000, 5000, 20000),
                new AssistantProperties.PrivacyNotice(NOTICE, "v1", "https://privacy.invalid/notice"),
                new AssistantProperties.Knowledge(null, null, null, null),
                new AssistantProperties.Integrations(
                        new AssistantProperties.MisterPlan("", "", false),
                        new AssistantProperties.Booking("", "", "", false, "OFFICIAL"),
                        new AssistantProperties.Apify("", "", "", false)));
    }

    private static final class TestHarness {
        private final KnowledgeSearchPort knowledge = mock(KnowledgeSearchPort.class);
        private final ChatModelPort chatModel = mock(ChatModelPort.class);
        private final AvailabilityPort misterPlan = sourcePort(SourceType.MISTER_PLAN);
        private final AvailabilityPort officialBooking = sourcePort(SourceType.BOOKING_OFFICIAL);
        private final AvailabilityPort apify = sourcePort(SourceType.BOOKING_APIFY);
        private final AvailabilityDiscrepancyPort discrepancies = mock(AvailabilityDiscrepancyPort.class);
        private final CheckAvailabilityUseCase availability;
        private final ChatOrchestrationUseCase orchestration;

        private TestHarness(GuestIntent.Type intentType, String bookingProvider, Duration deadline) {
            IntentClassificationPort classifier = mock(IntentClassificationPort.class);
            when(classifier.classify(anyString(), any(Locale.class)))
                    .thenReturn(new GuestIntent(intentType, null, null, null, null, List.of()));
            ConversationHistoryPort history = mock(ConversationHistoryPort.class);
            when(history.findActive(any(UUID.class))).thenReturn(Optional.empty());
            ContactOptionsPort noContacts = () -> List.of();
            ContactFallbackService contactFallback = new ContactFallbackService(noContacts);
            availability = new CheckAvailabilityUseCase(
                    misterPlan, List.of(officialBooking, apify), bookingProvider,
                    contactFallback, discrepancies, deadline);
            AnswerKnowledgeQuestionUseCase answerKnowledge = new AnswerKnowledgeQuestionUseCase(
                    knowledge, chatModel, contactFallback);
            ConversationContextService context = new ConversationContextService(
                    history, SessionRetentionPolicy.fixed(), Clock.systemUTC());
            orchestration = new ChatOrchestrationUseCase(
                    classifier,
                    context,
                    answerKnowledge,
                    availability,
                    new AnswerMixedQuestionUseCase(
                            answerKnowledge, availability, new LocalizedGuestReplyService()),
                    new AssistantSafetyPolicy());
            when(knowledge.search(anyString(), any())).thenReturn(List.of(new KnowledgeDocument(
                    "fixture-source",
                    AccommodationId.HOTEL_RURAL,
                    "Fixture evidence for the available facilities.",
                    new SourceAttribution(SourceType.WEB, "Official website", "https://source.invalid/fixture"))));
            when(chatModel.generate(anyString(), any(), any(Locale.class)))
                    .thenReturn("The answer is based on the accommodation information.");
        }

        private MockMvc api() {
            return MockMvcBuilders.standaloneSetup(new ChatController(orchestration, properties())).build();
        }

        private com.diegus.chatbotlallastra.domain.model.GuestReply checkAvailability() {
            return availability.checkAvailability(
                    CHECK_IN, CHECK_OUT, 2, AccommodationId.HOTEL_RURAL, List.of(), Locale.ENGLISH);
        }

        private static AvailabilityPort sourcePort(SourceType source) {
            AvailabilityPort port = mock(AvailabilityPort.class);
            when(port.source()).thenReturn(source);
            when(port.enabled()).thenReturn(false);
            return port;
        }
    }
}
