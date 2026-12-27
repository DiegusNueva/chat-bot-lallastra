package com.diegus.chatbotlallastra.infrastructure.inbound.rest;

import com.diegus.chatbotlallastra.application.usecase.AnswerKnowledgeQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.AnswerMixedQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.AssistantSafetyPolicy;
import com.diegus.chatbotlallastra.application.usecase.ChatOrchestrationUseCase;
import com.diegus.chatbotlallastra.application.usecase.CheckAvailabilityUseCase;
import com.diegus.chatbotlallastra.application.usecase.ContactFallbackService;
import com.diegus.chatbotlallastra.application.usecase.ConversationContextService;
import com.diegus.chatbotlallastra.application.usecase.LocalizedGuestReplyService;
import com.diegus.chatbotlallastra.application.usecase.ReservationPolicyUseCase;
import com.diegus.chatbotlallastra.domain.model.ContactChannel;
import com.diegus.chatbotlallastra.domain.model.ContactOption;
import com.diegus.chatbotlallastra.domain.model.GuestIntent;
import com.diegus.chatbotlallastra.domain.model.SessionRetentionPolicy;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityDiscrepancyPort;
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityPort;
import com.diegus.chatbotlallastra.domain.port.out.BookingRedirectionPort;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.domain.port.out.ConversationHistoryPort;
import com.diegus.chatbotlallastra.domain.port.out.IntentClassificationPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HotelBookingChannelIntegrationTest {
    private MockMvc api;

    @BeforeEach
    void setUp() {
        IntentClassificationPort classifier = mock(IntentClassificationPort.class);
        when(classifier.classify(any(), any())).thenReturn(
                new GuestIntent(GuestIntent.Type.INFORMATION, null, null, null, null, List.of()));

        ConversationHistoryPort history = mock(ConversationHistoryPort.class);
        when(history.findActive(any())).thenReturn(java.util.Optional.empty());
        ConversationContextService context = new ConversationContextService(
                history, SessionRetentionPolicy.fixed(), Clock.systemUTC());

        ContactFallbackService contacts = new ContactFallbackService(() -> List.of(
                new ContactOption(ContactChannel.PHONE, "+34 900 000 000")));
        AnswerKnowledgeQuestionUseCase knowledge = mock(AnswerKnowledgeQuestionUseCase.class);
        CheckAvailabilityUseCase availability = mock(CheckAvailabilityUseCase.class);
        AnswerMixedQuestionUseCase mixed = mock(AnswerMixedQuestionUseCase.class);
        BookingRedirectionPort redirection = request -> {
            if ("Azul".equalsIgnoreCase(request.roomName())) {
                return new com.diegus.chatbotlallastra.domain.model.BookingDestination(
                        com.diegus.chatbotlallastra.domain.model.BookingDestination.Kind.DEEP_LINK,
                        "https://booking.example/hotel",
                        com.diegus.chatbotlallastra.domain.model.BookingDestination.Reason.CONFIGURED);
            }
            return com.diegus.chatbotlallastra.domain.model.BookingDestination.none(
                    com.diegus.chatbotlallastra.domain.model.BookingDestination.Reason.MISSING);
        };
        ReservationPolicyUseCase policy = new ReservationPolicyUseCase(redirection);
        ChatOrchestrationUseCase orchestration = new ChatOrchestrationUseCase(
                classifier,
                context,
                knowledge,
                availability,
                mixed,
                new AssistantSafetyPolicy(),
                policy,
                contacts);
        api = MockMvcBuilders.standaloneSetup(new ChatController(orchestration, properties())).build();
    }

    @Test
    void bookingEligibleRoomIncludesConfiguredDestination() throws Exception {
        api.perform(post("/api/v1/chat")
                        .header("Accept-Language", "es")
                        .contentType("application/json")
                        .content(request("Quiero reservar la Azul por Booking", "hotel-rural")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString(
                        "https://booking.example/hotel")))
                .andExpect(jsonPath("$.sources[0].type").value("property-catalog"))
                .andExpect(jsonPath("$.fallback").value(false));
    }

    @Test
    void hidroUsesDirectContactWithoutBookingDestination() throws Exception {
        api.perform(post("/api/v1/chat")
                        .header("Accept-Language", "es")
                        .contentType("application/json")
                        .content(request("¿Puedo reservar la Hidro por Booking?", "hotel-rural")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("contacto directo"),
                        org.hamcrest.Matchers.containsString("+34 900 000 000"))))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("booking.example"))));
    }

    @Test
    void retiredUnitsAreNotExposedAsCatalogOrReservationRoutes() throws Exception {
        api.perform(post("/api/v1/chat")
                        .header("Accept-Language", "es")
                        .contentType("application/json")
                        .content(request("¿Cómo reservo la Rosa?", "hotel-rural")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString(
                        "No reconozco esa habitación")))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.anyOf(
                                org.hamcrest.Matchers.containsString("Rosa"),
                                org.hamcrest.Matchers.containsString("Golpeceri"),
                                org.hamcrest.Matchers.containsString("+34 900 000 000")))));

        api.perform(post("/api/v1/chat")
                        .header("Accept-Language", "es")
                        .contentType("application/json")
                        .content(request("¿Está disponible Golpeceri?", "apartamentos")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString(
                        "No reconozco esa habitación")))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.anyOf(
                                org.hamcrest.Matchers.containsString("Rosa"),
                                org.hamcrest.Matchers.containsString("Golpeceri"),
                                org.hamcrest.Matchers.containsString("booking.example")))));
    }

    @Test
    void dateRequestsNeverTurnTerminalUnitsIntoAvailabilityClaims() throws Exception {
        api.perform(post("/api/v1/chat")
                        .header("Accept-Language", "es")
                        .contentType("application/json")
                        .content("""
                                {
                                  "sessionId": "11111111-2222-4333-8444-555555555555",
                                  "message": "¿Está disponible la Rosa?",
                                  "accommodation": "hotel-rural",
                                  "checkIn": "2027-08-10",
                                  "checkOut": "2027-08-12",
                                  "adults": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString(
                        "No reconozco esa habitación")))
                .andExpect(jsonPath("$.confirmationRequired").value(false));

        api.perform(post("/api/v1/chat")
                        .header("Accept-Language", "es")
                        .contentType("application/json")
                        .content("""
                                {
                                  "sessionId": "11111111-2222-4333-8444-555555555555",
                                  "message": "¿Está disponible Golpeceri?",
                                  "accommodation": "apartamentos",
                                  "checkIn": "2027-08-10",
                                  "checkOut": "2027-08-12",
                                  "adults": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString(
                        "No reconozco esa habitación")))
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Golpeceri"))))
                .andExpect(jsonPath("$.confirmationRequired").value(false));

        api.perform(post("/api/v1/chat")
                        .header("Accept-Language", "es")
                        .contentType("application/json")
                        .content("""
                                {
                                  "sessionId": "11111111-2222-4333-8444-555555555555",
                                  "message": "¿Está disponible la Hidro?",
                                  "accommodation": "hotel-rural",
                                  "checkIn": "2027-08-10",
                                  "checkOut": "2027-08-12",
                                  "adults": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString(
                        "contacto directo")))
                .andExpect(jsonPath("$.confirmationRequired").value(false));
    }

    private AssistantProperties properties() {
        return new AssistantProperties(
                4000,
                "",
                new AssistantProperties.Ai("ollama", "ollama"),
                new AssistantProperties.Timeouts(2000, 15000, 3000, 5000, 20000),
                new AssistantProperties.PrivacyNotice("Notice", "v1", "https://privacy.invalid/notice"),
                new AssistantProperties.Knowledge("", "", "", ""),
                new AssistantProperties.Integrations(
                        new AssistantProperties.MisterPlan("", "", false),
                        new AssistantProperties.Booking("", "", "", false, "OFFICIAL"),
                        new AssistantProperties.Apify("", "", "", false)));
    }

    private String request(String message, String accommodation) {
        return """
                {
                  "sessionId": "11111111-2222-4333-8444-555555555555",
                  "message": "%s",
                  "accommodation": "%s"
                }
                """.formatted(message, accommodation);
    }
}
