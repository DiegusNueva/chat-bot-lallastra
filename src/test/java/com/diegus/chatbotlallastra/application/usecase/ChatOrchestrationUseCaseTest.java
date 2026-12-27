package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.BookingDestination;
import com.diegus.chatbotlallastra.domain.model.ConversationSession;
import com.diegus.chatbotlallastra.domain.model.ContactChannel;
import com.diegus.chatbotlallastra.domain.model.ContactOption;
import com.diegus.chatbotlallastra.domain.model.GuestIntent;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.LanguageCode;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.IntentClassificationPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ChatOrchestrationUseCaseTest {
    private IntentClassificationPort classifier;
    private ConversationContextService contextService;
    private AnswerKnowledgeQuestionUseCase knowledge;
    private CheckAvailabilityUseCase availability;
    private AnswerMixedQuestionUseCase mixed;
    private ChatOrchestrationUseCase orchestration;

    @BeforeEach
    void setUp() {
        classifier = mock(IntentClassificationPort.class);
        contextService = mock(ConversationContextService.class);
        knowledge = mock(AnswerKnowledgeQuestionUseCase.class);
        availability = mock(CheckAvailabilityUseCase.class);
        mixed = mock(AnswerMixedQuestionUseCase.class);
        orchestration = new ChatOrchestrationUseCase(
                classifier, contextService, knowledge, availability, mixed);
        when(contextService.updateContext(
                nullable(UUID.class),
                nullable(GuestIntent.class),
                nullable(AccommodationId.class),
                nullable(LocalDate.class),
                nullable(LocalDate.class),
                nullable(Integer.class),
                nullable(List.class),
                nullable(Locale.class)))
                .thenAnswer(invocation -> session(invocation.getArgument(0), invocation.getArgument(2),
                        invocation.getArgument(3), invocation.getArgument(4), invocation.getArgument(5),
                        invocation.getArgument(6), invocation.getArgument(7)));
    }

    @Test
    void routesInformationAvailabilityMixedAndUnclearRequestsWithoutCallingUnrelatedSources() {
        UUID sessionId = UUID.randomUUID();
        GuestIntent information = intent(GuestIntent.Type.INFORMATION);
        GuestIntent availabilityIntent = intent(GuestIntent.Type.AVAILABILITY);
        GuestIntent mixedIntent = intent(GuestIntent.Type.MIXED);
        when(classifier.classify("Do you serve breakfast?", Locale.ENGLISH)).thenReturn(information);
        when(classifier.classify("Is it available?", Locale.ENGLISH)).thenReturn(availabilityIntent);
        when(classifier.classify("Is breakfast included and is it available?", Locale.ENGLISH))
                .thenReturn(mixedIntent);
        when(classifier.classify("Hello", Locale.ENGLISH))
                .thenReturn(intent(GuestIntent.Type.CONVERSATIONAL));
        when(classifier.classify("Maybe?", Locale.ENGLISH)).thenReturn(intent(GuestIntent.Type.UNCLEAR));
        when(knowledge.answer(
                anyString(), nullable(AccommodationId.class), nullable(Locale.class)))
                .thenReturn(reply(SourceType.WEB));
        when(knowledge.answerConversational("Hello", Locale.ENGLISH))
                .thenReturn(new GuestReply("Hello, how are you?", List.of(), false, false));
        when(availability.checkAvailability(
                nullable(LocalDate.class),
                nullable(LocalDate.class),
                nullable(Integer.class),
                nullable(AccommodationId.class),
                nullable(List.class),
                nullable(Locale.class)))
                .thenReturn(reply(SourceType.MISTER_PLAN));
        when(mixed.answer(
                anyString(),
                nullable(AccommodationId.class),
                nullable(LocalDate.class),
                nullable(LocalDate.class),
                nullable(Integer.class),
                nullable(List.class),
                nullable(Boolean.class),
                nullable(Locale.class)))
                .thenReturn(new GuestReply("Breakfast is served; availability is subject to confirmation.",
                        List.of(source(SourceType.WEB), source(SourceType.MISTER_PLAN)), true, false));

        assertThat(orchestration.answer(sessionId, "Do you serve breakfast?", AccommodationId.HOTEL_RURAL,
                null, null, null, List.of(), Locale.ENGLISH).sources())
                .extracting(SourceAttribution::type).containsExactly(SourceType.WEB);
        assertThat(orchestration.answer(sessionId, "Is it available?", AccommodationId.HOTEL_RURAL,
                null, null, null, List.of(), Locale.ENGLISH).sources())
                .extracting(SourceAttribution::type).containsExactly(SourceType.MISTER_PLAN);
        assertThat(orchestration.answer(sessionId, "Is breakfast included and is it available?",
                AccommodationId.HOTEL_RURAL, null, null, null, List.of(), Locale.ENGLISH).sources())
                .extracting(SourceAttribution::type).containsExactly(SourceType.WEB, SourceType.MISTER_PLAN);

        GuestReply conversational = orchestration.answer(sessionId, "Hello", null,
                null, null, null, List.of(), Locale.ENGLISH);
        assertThat(conversational.answer()).contains("how are you");

        GuestReply unclear = orchestration.answer(sessionId, "Maybe?", null,
                null, null, null, List.of(), Locale.ENGLISH);
        assertThat(unclear.fallback()).isFalse();
        verify(knowledge, times(1)).answer(anyString(), any(), any());
        verify(knowledge).answerConversational("Hello", Locale.ENGLISH);
        verify(availability, times(1)).checkAvailability(
                nullable(LocalDate.class),
                nullable(LocalDate.class),
                nullable(Integer.class),
                nullable(AccommodationId.class),
                nullable(List.class),
                nullable(Locale.class));
        verify(mixed, times(1)).answer(
                anyString(),
                nullable(AccommodationId.class),
                nullable(LocalDate.class),
                nullable(LocalDate.class),
                nullable(Integer.class),
                nullable(List.class),
                nullable(Boolean.class),
                nullable(Locale.class));
    }

    @Test
    void answersOutOfScopeRequestsWithLocalizedGuidanceWithoutCallingSources() {
        when(classifier.classify("Book me a flight", Locale.forLanguageTag("es")))
                .thenReturn(intent(GuestIntent.Type.OUT_OF_SCOPE));
        GuestReply reply = orchestration.answer(UUID.randomUUID(), "Book me a flight", null,
                null, null, null, List.of(), Locale.forLanguageTag("es"));
        assertThat(reply.answer()).containsIgnoringCase("alojamiento");
        assertThat(reply.sources()).isEmpty();
        verifyNoInteractions(knowledge, availability, mixed);
    }

    @Test
    void preservesClassifierAccommodationWhenRoutingScopedRecommendations() {
        String message = "Where can I eat near the apartments?";
        GuestIntent apartmentInformation = new GuestIntent(
                GuestIntent.Type.INFORMATION, AccommodationId.APARTAMENTOS,
                null, null, null, List.of());
        when(classifier.classify(message, Locale.ENGLISH)).thenReturn(apartmentInformation);
        doReturn(session(UUID.randomUUID(), AccommodationId.APARTAMENTOS, null, null,
                null, List.of(), Locale.ENGLISH))
                .when(contextService)
                .updateContext(any(), eq(apartmentInformation), isNull(), isNull(), isNull(),
                        isNull(), any(), eq(Locale.ENGLISH));
        GuestReply expected = new GuestReply(
                "Restaurante La Puente",
                List.of(source(SourceType.PROPERTY_CATALOG)),
                true,
                false);
        when(knowledge.answer(message, AccommodationId.APARTAMENTOS, Locale.ENGLISH)).thenReturn(expected);

        GuestReply reply = orchestration.answer(
                UUID.randomUUID(), message, null, null, null, null, List.of(), Locale.ENGLISH);

        assertThat(reply).isEqualTo(expected);
        verify(knowledge).answer(message, AccommodationId.APARTAMENTOS, Locale.ENGLISH);
        verifyNoInteractions(availability, mixed);
    }

    @Test
    void addsBookingSurchargeOnlyToExplicitBookingReservationRequests() {
        when(classifier.classify("Quiero reservar por Booking", Locale.forLanguageTag("es")))
                .thenReturn(intent(GuestIntent.Type.INFORMATION));
        when(classifier.classify("¿Qué precios aparecen en Booking?", Locale.forLanguageTag("es")))
                .thenReturn(intent(GuestIntent.Type.INFORMATION));
        when(knowledge.answer(anyString(), any(), eq(Locale.forLanguageTag("es"))))
                .thenReturn(reply(SourceType.WEB));

        GuestReply reservation = orchestration.answer(
                UUID.randomUUID(), "Quiero reservar por Booking", AccommodationId.HOTEL_RURAL,
                null, null, null, List.of(), Locale.forLanguageTag("es"));
        GuestReply generalBookingQuestion = orchestration.answer(
                UUID.randomUUID(), "¿Qué precios aparecen en Booking?", AccommodationId.HOTEL_RURAL,
                null, null, null, List.of(), Locale.forLanguageTag("es"));

        assertThat(reservation.answer()).contains("5 €");
        assertThat(generalBookingQuestion.answer()).doesNotContain("5 €");
    }

    @Test
    void enforcesNamedRoomReservationRoutesBeforeAvailabilityOrSurcharge() {
        when(classifier.classify(anyString(), eq(Locale.forLanguageTag("es"))))
                .thenReturn(intent(GuestIntent.Type.INFORMATION));
        var destination = new BookingDestination(
                BookingDestination.Kind.DEEP_LINK,
                "https://booking.example/hotel",
                BookingDestination.Reason.CONFIGURED);
        ReservationPolicyUseCase policy = new ReservationPolicyUseCase(
                request -> destination);
        ContactFallbackService contacts = new ContactFallbackService(() -> List.of(
                new ContactOption(ContactChannel.PHONE, "+34 900 000 000")));
        orchestration = new ChatOrchestrationUseCase(
                classifier, contextService, knowledge, availability, mixed,
                new AssistantSafetyPolicy(), policy, contacts);

        GuestReply booking = orchestration.answer(
                UUID.randomUUID(), "Quiero reservar la Azul por Booking", AccommodationId.HOTEL_RURAL,
                null, null, null, List.of(), Locale.forLanguageTag("es"));
        GuestReply direct = orchestration.answer(
                UUID.randomUUID(), "Quiero reservar la Hidro por Booking", AccommodationId.HOTEL_RURAL,
                null, null, null, List.of(), Locale.forLanguageTag("es"));
        GuestReply retired = orchestration.answer(
                UUID.randomUUID(), "Quiero reservar la Rosa", AccommodationId.HOTEL_RURAL,
                null, null, null, List.of(), Locale.forLanguageTag("es"));

        assertThat(booking.answer()).contains("https://booking.example/hotel")
                .doesNotContain("5 €");
        assertThat(direct.answer()).containsIgnoringCase("contacto directo")
                .contains("+34 900 000 000")
                .doesNotContain("booking.example");
        assertThat(retired.answer()).containsIgnoringCase("No reconozco esa habitación")
                .doesNotContain("Rosa", "Golpeceri", "+34 900 000 000", "booking.example");
        verifyNoInteractions(knowledge, availability, mixed);
    }

    private GuestIntent intent(GuestIntent.Type type) {
        return new GuestIntent(type, null, null, null, null, List.of());
    }

    private GuestReply reply(SourceType type) {
        return new GuestReply("A grounded answer.", List.of(source(type)), true, false);
    }

    private SourceAttribution source(SourceType type) {
        return new SourceAttribution(type, type.name(), null);
    }

    private ConversationSession session(
            UUID id, AccommodationId accommodation, LocalDate checkIn, LocalDate checkOut,
            Integer adults, List<Integer> childrenAges, Locale locale) {
        Instant now = Instant.parse("2026-12-22T12:00:00Z");
        return new ConversationSession(id, accommodation, checkIn, checkOut, adults, childrenAges,
                "es".equals(locale.getLanguage()) ? LanguageCode.ES : LanguageCode.EN, now, now,
                com.diegus.chatbotlallastra.domain.model.SessionRetentionPolicy.fixed().expirationFrom(now));
    }
}
