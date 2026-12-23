package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.CatalogAccommodation;
import com.diegus.chatbotlallastra.domain.model.CatalogRoom;
import com.diegus.chatbotlallastra.domain.model.CatalogSeason;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.model.ReservationChannel;
import com.diegus.chatbotlallastra.domain.model.ReservationChannelPolicy;
import com.diegus.chatbotlallastra.domain.model.RoomConfiguration;
import com.diegus.chatbotlallastra.domain.model.SeasonalRoomRate;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import com.diegus.chatbotlallastra.domain.port.out.PropertyCatalogPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AnswerKnowledgeQuestionUseCaseTest {
    private KnowledgeSearchPort searchPort;
    private ChatModelPort chatModel;
    private ContactFallbackService fallbackService;
    private AnswerKnowledgeQuestionUseCase useCase;

    @BeforeEach
    void setUp() {
        searchPort = mock(KnowledgeSearchPort.class);
        chatModel = mock(ChatModelPort.class);
        fallbackService = new ContactFallbackService(List::of);
        useCase = new AnswerKnowledgeQuestionUseCase(searchPort, chatModel, fallbackService);
    }

    @Test
    void answersSupportedFactsInGuestLanguageAndPreservesWebAttribution() {
        SourceAttribution source = new SourceAttribution(SourceType.WEB, "Hotel Rural La Llastra",
                "https://hotel.example.test/servicios");
        KnowledgeDocument evidence = new KnowledgeDocument("hotel-services", AccommodationId.HOTEL_RURAL,
                "El hotel ofrece desayuno.", source);
        when(searchPort.search("¿Hay desayuno?", AccommodationId.HOTEL_RURAL)).thenReturn(List.of(evidence));
        when(chatModel.generate(eq("¿Hay desayuno?"), eq(List.of(evidence)), eq(Locale.forLanguageTag("es"))))
                .thenReturn("Sí, el hotel ofrece desayuno.");

        GuestReply reply = useCase.answer("¿Hay desayuno?", AccommodationId.HOTEL_RURAL, Locale.forLanguageTag("es"));

        assertThat(reply.answer()).contains("desayuno");
        assertThat(reply.grounded()).isTrue();
        assertThat(reply.fallback()).isFalse();
        assertThat(reply.sources()).containsExactly(source);
    }

    @Test
    void clarifiesAccommodationWhenQuestionIsAmbiguous() {
        when(searchPort.search("Do you have parking?", null)).thenReturn(List.of());

        GuestReply reply = useCase.answer("Do you have parking?", null, Locale.ENGLISH);

        assertThat(reply.answer()).containsIgnoringCase("which accommodation");
        assertThat(reply.grounded()).isFalse();
        assertThat(reply.fallback()).isFalse();
        assertThat(reply.sources()).isEmpty();
        org.mockito.Mockito.verifyNoInteractions(chatModel);
    }

    @Test
    void usesLocalizedContactFallbackWhenEvidenceIsMissingOrTheModelFails() {
        when(searchPort.search("¿Aceptáis mascotas?", AccommodationId.APARTAMENTOS)).thenReturn(List.of());

        GuestReply noEvidence = useCase.answer("¿Aceptáis mascotas?", AccommodationId.APARTAMENTOS,
                Locale.forLanguageTag("es"));

        assertThat(noEvidence.answer()).contains("No podemos confirmar");
        assertThat(noEvidence.grounded()).isFalse();
        assertThat(noEvidence.fallback()).isTrue();

        KnowledgeDocument evidence = new KnowledgeDocument("policy", AccommodationId.APARTAMENTOS,
                "Información publicada.", new SourceAttribution(SourceType.WEB, "Apartamentos", null));
        when(searchPort.search("Pets?", AccommodationId.APARTAMENTOS)).thenReturn(List.of(evidence));
        when(chatModel.generate(eq("Pets?"), any(), eq(Locale.ENGLISH))).thenThrow(new IllegalStateException("private"));

        GuestReply modelFailure = useCase.answer("Pets?", AccommodationId.APARTAMENTOS, Locale.ENGLISH);

        assertThat(modelFailure.answer()).contains("cannot confirm");
        assertThat(modelFailure.grounded()).isFalse();
        assertThat(modelFailure.fallback()).isTrue();
        assertThat(modelFailure.sources()).extracting(SourceAttribution::type)
                .containsExactly(SourceType.FALLBACK);
    }

    @Test
    void asksTheModelToTurnCatalogPricesIntoNaturalLanguage() {
        when(searchPort.search("¿Cuánto cuesta una habitación?", AccommodationId.HOTEL_RURAL))
                .thenReturn(List.of());
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findAccommodation(AccommodationId.HOTEL_RURAL))
                .thenReturn(Optional.of(new CatalogAccommodation(
                        1, AccommodationId.HOTEL_RURAL, "Hotel Rural", "Alojamiento rural")));
        when(catalog.findRooms(AccommodationId.HOTEL_RURAL)).thenReturn(List.of(new CatalogRoom(
                101, true, "Doble", true, List.of(new SeasonalRoomRate(
                        CatalogSeason.ALTA, new java.math.BigDecimal("110.00"),
                        new java.math.BigDecimal("25.00"))))));
        when(catalog.findApartments(AccommodationId.HOTEL_RURAL)).thenReturn(List.of());
        when(chatModel.generate(
                eq("¿Cuánto cuesta una habitación?"), any(), eq(Locale.forLanguageTag("es"))))
                .thenReturn("Las habitaciones dobles cuestan 110.00 EUR en temporada alta y el suplemento "
                        + "de cama supletoria es de 25.00 EUR.");
        useCase = new AnswerKnowledgeQuestionUseCase(searchPort, chatModel, fallbackService, catalog);

        GuestReply reply = useCase.answer(
                "¿Cuánto cuesta una habitación?", AccommodationId.HOTEL_RURAL, Locale.forLanguageTag("es"));

        assertThat(reply.answer()).contains("110.00 EUR", "suplemento de cama supletoria");
        assertThat(reply.sources()).extracting(SourceAttribution::type)
                .containsExactly(SourceType.PROPERTY_CATALOG);
        assertThat(reply.fallback()).isFalse();
        org.mockito.Mockito.verifyNoInteractions(searchPort);
        org.mockito.Mockito.verify(chatModel).generate(
                eq("¿Cuánto cuesta una habitación?"),
                argThat(evidence -> evidence.size() == 1
                        && evidence.getFirst().source().type() == SourceType.PROPERTY_CATALOG
                        && evidence.getFirst().content().contains("ALTA base price 110.00 EUR")),
                eq(Locale.forLanguageTag("es")));
    }

    @Test
    void sendsConversationalMessagesToTheModelWithoutKnowledgeEvidence() {
        when(chatModel.generate("Hola", List.of(), Locale.forLanguageTag("es")))
                .thenReturn("Hola, ¿qué tal estás? Estoy aquí para ayudarte con La Llastra.");

        GuestReply reply = useCase.answerConversational("Hola", Locale.forLanguageTag("es"));

        assertThat(reply.answer()).contains("qué tal");
        assertThat(reply.grounded()).isFalse();
        assertThat(reply.fallback()).isFalse();
        assertThat(reply.sources()).isEmpty();
    }

    @Test
    void answersRoomConfigurationDirectlyFromApprovedCatalogFacts() {
        when(searchPort.search("¿Cómo es la Ducha?", AccommodationId.HOTEL_RURAL))
                .thenReturn(List.of());
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findAccommodation(AccommodationId.HOTEL_RURAL))
                .thenReturn(Optional.of(new CatalogAccommodation(
                        1, AccommodationId.HOTEL_RURAL, "Hotel Rural", "Alojamiento rural")));
        when(catalog.findRooms(AccommodationId.HOTEL_RURAL)).thenReturn(List.of(
                new CatalogRoom(
                        107, "Ducha", true, "Doble", true, List.of(),
                        List.of(
                                new RoomConfiguration("CATALOG", "DOBLE", 2, 120, 2, false),
                                new RoomConfiguration("MISTER_PLAN", "TRIPLE", 2, 120, 3, true)),
                        List.of(
                                new ReservationChannelPolicy(ReservationChannel.BOOKING, true, null),
                                new ReservationChannelPolicy(ReservationChannel.MISTER_PLAN, true, null))),
                new CatalogRoom(105, "Rosa", true, "Doble", false, List.of())));
        when(catalog.findApartments(AccommodationId.HOTEL_RURAL)).thenReturn(List.of());
        useCase = new AnswerKnowledgeQuestionUseCase(searchPort, chatModel, fallbackService, catalog);

        GuestReply reply = useCase.answer(
                "¿Cómo es la Ducha?", AccommodationId.HOTEL_RURAL, Locale.forLanguageTag("es"));

        assertThat(reply.answer()).contains(
                "La habitación Ducha puede ser doble con dos camas de 1,20 m.",
                "Para Mister Plan, triple con dos camas de 1,20 m y una cama supletoria.");
        assertThat(reply.sources()).extracting(SourceAttribution::type)
                .containsExactly(SourceType.PROPERTY_CATALOG);
        org.mockito.Mockito.verifyNoInteractions(chatModel);
    }
}
