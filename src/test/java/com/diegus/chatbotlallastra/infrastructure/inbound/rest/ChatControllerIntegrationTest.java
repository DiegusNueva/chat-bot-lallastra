package com.diegus.chatbotlallastra.infrastructure.inbound.rest;

import com.diegus.chatbotlallastra.application.usecase.ChatOrchestrationUseCase;
import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChatControllerIntegrationTest {
    private final ChatOrchestrationUseCase useCase = mock(ChatOrchestrationUseCase.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ChatController(useCase, properties()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void normalAnswersIncludeLocalizedEvidenceAndConfiguredPrivacyNotice() throws Exception {
        SourceAttribution source = new SourceAttribution(SourceType.WEB, "Hotel website",
                "https://hotel.example.test/services");
        when(useCase.answer(any(UUID.class), eq("¿Hay desayuno?"), eq(AccommodationId.HOTEL_RURAL), isNull(), isNull(),
                isNull(), isNull(), eq(Locale.forLanguageTag("es"))))
                .thenReturn(new GuestReply("Sí, hay desayuno.", List.of(source), true, false));

        mockMvc.perform(post("/api/v1/chat")
                        .header("Accept-Language", "es")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("¿Hay desayuno?", "hotel-rural")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.answer").value("Sí, hay desayuno."))
                .andExpect(jsonPath("$.sources[0].type").value("web"))
                .andExpect(jsonPath("$.sources[0].reference").value("https://hotel.example.test/services"))
                .andExpect(jsonPath("$.grounded").value(true))
                .andExpect(jsonPath("$.fallback").value(false))
                .andExpect(jsonPath("$.privacyNotice.text").value("Retention notice in both supported languages."))
                .andExpect(jsonPath("$.privacyNotice.version").value("2026-12"))
                .andExpect(jsonPath("$.privacyNotice.url").value("https://privacy.example.test/notice"));
    }

    @Test
    void fallbackAndEnglishAnswersAlsoIncludePrivacyNotice() throws Exception {
        when(useCase.answer(any(UUID.class), eq("Can I bring a pet?"), eq(AccommodationId.APARTAMENTOS), isNull(), isNull(),
                isNull(), isNull(), eq(Locale.ENGLISH)))
                .thenReturn(new GuestReply("We cannot confirm this information right now.",
                        List.of(new SourceAttribution(SourceType.FALLBACK, "Contact fallback", null)),
                        false, true));

        mockMvc.perform(post("/api/v1/chat")
                        .header("Accept-Language", "en")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("Can I bring a pet?", "apartamentos")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grounded").value(false))
                .andExpect(jsonPath("$.fallback").value(true))
                .andExpect(jsonPath("$.privacyNotice.text").isNotEmpty())
                .andExpect(jsonPath("$.privacyNotice.version").isNotEmpty())
                .andExpect(jsonPath("$.privacyNotice.url").isNotEmpty());
    }

    @Test
    void exposesGroundedCatalogServiceAnswersAndLateArrivalQualification() throws Exception {
        when(useCase.answer(any(UUID.class), eq("¿Qué pasa si llego después de las 20:00?"),
                eq(AccommodationId.HOTEL_RURAL), isNull(), isNull(), isNull(), isNull(),
                eq(Locale.forLanguageTag("es"))))
                .thenReturn(new GuestReply(
                        "Si llegas después de las 20:00, debes contactar con el establecimiento. "
                                + "La llegada tardía no está garantizada.",
                        List.of(new SourceAttribution(
                                SourceType.PROPERTY_CATALOG, "Catálogo de alojamientos", null)),
                        true,
                        false));

        mockMvc.perform(post("/api/v1/chat")
                        .header("Accept-Language", "es")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("¿Qué pasa si llego después de las 20:00?", "hotel-rural")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(
                        "Si llegas después de las 20:00, debes contactar con el establecimiento. "
                                + "La llegada tardía no está garantizada."))
                .andExpect(jsonPath("$.sources[0].type").value("property-catalog"))
                .andExpect(jsonPath("$.grounded").value(true))
                .andExpect(jsonPath("$.fallback").value(false));
    }

    @Test
    void missingAccommodationReceivesALocalizedClarificationWithoutPropertyEvidence() throws Exception {
        when(useCase.answer(any(UUID.class), eq("Do you have parking?"), isNull(), isNull(), isNull(), isNull(),
                isNull(), eq(Locale.ENGLISH)))
                .thenReturn(new GuestReply("Which accommodation do you mean?", List.of(), false, false));

        mockMvc.perform(post("/api/v1/chat").header("Accept-Language", "en")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("Do you have parking?", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Which accommodation do you mean?"))
                .andExpect(jsonPath("$.sources").isEmpty())
                .andExpect(jsonPath("$.grounded").value(false))
                .andExpect(jsonPath("$.fallback").value(false))
                .andExpect(jsonPath("$.privacyNotice.version").value("2026-12"));
    }

    @Test
    void rejectsMalformedSessionBlankOrOversizedMessageAndUnsupportedAccommodation() throws Exception {
        mockMvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"not-a-uuid\",\"message\":\"hello\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                        .content(request(" ", null)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                        .content(request("x".repeat(4001), null)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                        .content(request("Hello", "unknown")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void routesAvailabilityRequestFieldsAndReturnsConfirmationRequirement() throws Exception {
        ChatOrchestrationUseCase orchestration = mock(ChatOrchestrationUseCase.class);
        SourceAttribution source = new SourceAttribution(SourceType.MISTER_PLAN, "Mister Plan", null);
        when(orchestration.answer(any(UUID.class), eq("Is there availability?"), eq(AccommodationId.APARTAMENTOS),
                eq(LocalDate.parse("2027-06-10")), eq(LocalDate.parse("2027-06-12")), eq(2),
                eq(List.of(7)), eq(Locale.ENGLISH)))
                .thenReturn(new GuestReply("The accommodation is available, subject to confirmation.",
                        List.of(source), true, false, true));
        MockMvc availabilityMvc = MockMvcBuilders
                .standaloneSetup(new ChatController(orchestration, properties()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        var request = new java.util.LinkedHashMap<String, Object>();
        request.put("sessionId", UUID.randomUUID().toString());
        request.put("message", "Is there availability?");
        request.put("accommodation", "apartamentos");
        request.put("checkIn", "2027-06-10");
        request.put("checkOut", "2027-06-12");
        request.put("adults", 2);
        request.put("childrenAges", List.of(7));

        availabilityMvc.perform(post("/api/v1/chat").header("Accept-Language", "en")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sources[0].type").value("mister-plan"))
                .andExpect(jsonPath("$.confirmationRequired").value(true))
                .andExpect(jsonPath("$.grounded").value(true))
                .andExpect(jsonPath("$.fallback").value(false));
    }

    @Test
    void unexpectedFailuresUseProblemDetailsWithoutInternalInformation() throws Exception {
        when(useCase.answer(any(UUID.class), eq("Hello"), isNull(), isNull(), isNull(), isNull(), isNull(),
                eq(Locale.ENGLISH)))
                .thenThrow(new IllegalStateException("private secret"));

        mockMvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                        .content(request("Hello", null)))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("The request could not be completed."))
                .andExpect(result -> {
                    String body = result.getResponse().getContentAsString();
                    org.assertj.core.api.Assertions.assertThat(body)
                            .doesNotContain("private secret", "IllegalStateException", "stackTrace");
                });
    }

    private AssistantProperties properties() {
        return new AssistantProperties(4000, "", new AssistantProperties.Ai("ollama", "ollama"),
                new AssistantProperties.Timeouts(2000, 15000, 3000, 5000, 20000),
                new AssistantProperties.PrivacyNotice("Retention notice in both supported languages.",
                        "2026-12", "https://privacy.example.test/notice"),
                new AssistantProperties.Knowledge(null, null, null, null),
                new AssistantProperties.Integrations(null, null, null));
    }

    private String request(String message, String accommodation) throws Exception {
        var request = new java.util.LinkedHashMap<String, Object>();
        request.put("sessionId", UUID.randomUUID().toString());
        request.put("message", message);
        if (accommodation != null) {
            request.put("accommodation", accommodation);
        }
        return objectMapper.writeValueAsString(request);
    }
}
