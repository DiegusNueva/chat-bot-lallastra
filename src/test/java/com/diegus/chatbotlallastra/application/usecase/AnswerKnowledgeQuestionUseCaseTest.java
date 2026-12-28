package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.AccommodationFact;
import com.diegus.chatbotlallastra.domain.model.AccommodationScope;
import com.diegus.chatbotlallastra.domain.model.CatalogAccommodation;
import com.diegus.chatbotlallastra.domain.model.CatalogRoom;
import com.diegus.chatbotlallastra.domain.model.CatalogSeason;
import com.diegus.chatbotlallastra.domain.model.GuestInformationCatalog;
import com.diegus.chatbotlallastra.domain.model.GuestInformationCategory;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.InformationVersion;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.model.NearbyRecommendation;
import com.diegus.chatbotlallastra.domain.model.ReservationChannel;
import com.diegus.chatbotlallastra.domain.model.ReservationChannelPolicy;
import com.diegus.chatbotlallastra.domain.model.RecommendationKind;
import com.diegus.chatbotlallastra.domain.model.RecommendationLabel;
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
import java.time.Instant;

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
                                new ReservationChannelPolicy(ReservationChannel.MISTER_PLAN, true, null)))));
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

    @Test
    void answersHotelPetPolicyDirectlyFromVersionedCatalogFacts() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findGuestInformation(AccommodationId.HOTEL_RURAL))
                .thenReturn(Optional.of(new GuestInformationCatalog(
                        informationVersion(),
                        List.of(new AccommodationFact(
                                "hotel_pets",
                                GuestInformationCategory.POLICY,
                                AccommodationScope.HOTEL,
                                "Mascotas en el hotel",
                                "Pets at the hotel",
                                "En el hotel no se admiten mascotas.",
                                "The hotel does not allow pets.",
                                20)),
                        List.of())));
        useCase = new AnswerKnowledgeQuestionUseCase(searchPort, chatModel, fallbackService, catalog);

        GuestReply reply = useCase.answer(
                "¿Se admiten mascotas en el hotel?",
                AccommodationId.HOTEL_RURAL,
                Locale.forLanguageTag("es"));

        assertThat(reply.answer()).isEqualTo("Mascotas en el hotel: En el hotel no se admiten mascotas.");
        assertThat(reply.grounded()).isTrue();
        assertThat(reply.sources()).extracting(SourceAttribution::type)
                .containsExactly(SourceType.PROPERTY_CATALOG);
        org.mockito.Mockito.verifyNoInteractions(chatModel, searchPort);
    }

    @Test
    void answersSmokingPolicyForHotelAndApartmentsFromVersionedCatalogFacts() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findGuestInformation(any())).thenReturn(
                Optional.of(new GuestInformationCatalog(
                        informationVersion(),
                        List.of(new AccommodationFact(
                                "smoking_policy",
                                GuestInformationCategory.POLICY,
                                AccommodationScope.BOTH,
                                "Política sobre fumar",
                                "Smoking policy",
                                "Solo se puede fumar en la terraza exterior; no se permite fumar "
                                        + "en las habitaciones del hotel ni dentro de los apartamentos.",
                                "Smoking is only allowed on the outdoor terrace; smoking is not "
                                        + "permitted in hotel rooms or inside the apartments.",
                                32)),
                        List.of())));
        useCase = new AnswerKnowledgeQuestionUseCase(searchPort, chatModel, fallbackService, catalog);

        GuestReply hotel = useCase.answer(
                "¿Se puede fumar en las habitaciones del hotel?",
                AccommodationId.HOTEL_RURAL,
                Locale.forLanguageTag("es"));
        GuestReply apartments = useCase.answer(
                "Can I smoke inside the apartments?",
                AccommodationId.APARTAMENTOS,
                Locale.ENGLISH);

        assertThat(hotel.answer()).contains(
                "Solo se puede fumar en la terraza exterior",
                "no se permite fumar en las habitaciones del hotel");
        assertThat(apartments.answer()).contains(
                "Smoking is only allowed on the outdoor terrace",
                "not permitted in hotel rooms");
        assertThat(List.of(hotel, apartments)).allSatisfy(reply -> {
            assertThat(reply.grounded()).isTrue();
            assertThat(reply.sources()).extracting(SourceAttribution::type)
                    .containsExactly(SourceType.PROPERTY_CATALOG);
        });
        org.mockito.Mockito.verifyNoInteractions(chatModel, searchPort);
    }

    @Test
    void answersPoliciesWithExactConstraintsInBothAccommodationScopes() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findGuestInformation(any())).thenReturn(Optional.of(new GuestInformationCatalog(
                informationVersion(),
                List.of(
                        new AccommodationFact(
                                "minimum_stay_high_season",
                                GuestInformationCategory.POLICY,
                                AccommodationScope.BOTH,
                                "Estancia mínima en temporada alta",
                                "Minimum stay in high season",
                                "La estancia mínima en temporada alta es de 4 noches.",
                                "The minimum stay in high season is 4 nights.",
                                10),
                        new AccommodationFact(
                                "apartments_pets",
                                GuestInformationCategory.POLICY,
                                AccommodationScope.APARTMENTS,
                                "Mascotas en los apartamentos",
                                "Pets in the apartments",
                                "En los apartamentos se admite una mascota pequeña de menos de 7 kg.",
                                "The apartments allow one small pet weighing less than 7 kg.",
                                21),
                        new AccommodationFact(
                                "minimum_reservation_amount",
                                GuestInformationCategory.POLICY,
                                AccommodationScope.BOTH,
                                "Importe mínimo de reserva",
                                "Minimum reservation amount",
                                "No existe importe mínimo de reserva.",
                                "There is no minimum reservation amount.",
                                30),
                        new AccommodationFact(
                                "free_cancellation",
                                GuestInformationCategory.POLICY,
                                AccommodationScope.BOTH,
                                "Cancelación",
                                "Cancellation",
                                "La cancelación es gratuita.",
                                "Cancellation is free.",
                                31)),
                List.of())));
        useCase = new AnswerKnowledgeQuestionUseCase(searchPort, chatModel, fallbackService, catalog);

        GuestReply minimumStay = useCase.answer(
                "What is the minimum stay in high season?",
                AccommodationId.HOTEL_RURAL,
                Locale.ENGLISH);
        GuestReply pets = useCase.answer(
                "Can one small pet weighing less than 7 kg stay?",
                AccommodationId.APARTAMENTOS,
                Locale.ENGLISH);
        GuestReply amount = useCase.answer(
                "¿Existe importe mínimo de reserva?",
                AccommodationId.APARTAMENTOS,
                Locale.forLanguageTag("es"));
        GuestReply cancellation = useCase.answer(
                "Is cancellation free?",
                AccommodationId.APARTAMENTOS,
                Locale.ENGLISH);

        assertThat(minimumStay.answer()).contains("4 nights");
        assertThat(pets.answer()).contains("less than 7 kg");
        assertThat(amount.answer()).contains("No existe importe mínimo de reserva");
        assertThat(cancellation.answer()).contains("Cancellation is free");
        assertThat(List.of(minimumStay, pets, amount, cancellation))
                .allSatisfy(reply -> {
                    assertThat(reply.grounded()).isTrue();
                    assertThat(reply.sources()).extracting(SourceAttribution::type)
                            .containsExactly(SourceType.PROPERTY_CATALOG);
                });
        org.mockito.Mockito.verifyNoInteractions(chatModel, searchPort);
    }

    @Test
    void answersServicesSchedulesAndLateArrivalWithoutInventingGuarantees() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findGuestInformation(any())).thenReturn(Optional.of(new GuestInformationCatalog(
                informationVersion(),
                List.of(
                        new AccommodationFact(
                                "hotel_breakfast",
                                GuestInformationCategory.SERVICE,
                                AccommodationScope.HOTEL,
                                "Desayuno del hotel",
                                "Hotel breakfast",
                                "El hotel incluye desayuno casero; no es buffet.",
                                "The hotel includes homemade breakfast; it is not a buffet.",
                                50),
                        new AccommodationFact(
                                "apartments_breakfast",
                                GuestInformationCategory.SERVICE,
                                AccommodationScope.APARTMENTS,
                                "Desayuno de los apartamentos",
                                "Apartments breakfast",
                                "Los apartamentos no incluyen desayuno.",
                                "The apartments do not include breakfast.",
                                51),
                        new AccommodationFact(
                                "hotel_check_in",
                                GuestInformationCategory.SCHEDULE,
                                AccommodationScope.HOTEL,
                                "Entrada en el hotel",
                                "Hotel check-in",
                                "La hora de llegada en el hotel es a las 15:00.",
                                "Hotel check-in is at 15:00.",
                                40),
                        new AccommodationFact(
                                "hotel_check_out",
                                GuestInformationCategory.SCHEDULE,
                                AccommodationScope.HOTEL,
                                "Salida del hotel",
                                "Hotel check-out",
                                "La hora de salida en el hotel es a las 12:00.",
                                "Hotel check-out is at 12:00.",
                                41),
                        new AccommodationFact(
                                "apartments_check_in",
                                GuestInformationCategory.SCHEDULE,
                                AccommodationScope.APARTMENTS,
                                "Entrada en los apartamentos",
                                "Apartments check-in",
                                "La hora de llegada en los apartamentos es a las 17:00.",
                                "Apartments check-in is at 17:00.",
                                42),
                        new AccommodationFact(
                                "apartments_check_out",
                                GuestInformationCategory.SCHEDULE,
                                AccommodationScope.APARTMENTS,
                                "Salida de los apartamentos",
                                "Apartments check-out",
                                "La hora de salida en los apartamentos es a las 12:00.",
                                "Apartments check-out is at 12:00.",
                                43),
                        new AccommodationFact(
                                "hotel_late_arrival",
                                GuestInformationCategory.SCHEDULE,
                                AccommodationScope.HOTEL,
                                "Llegadas al hotel después de las 20:00",
                                "Hotel arrivals after 20:00",
                                "Si llegas al hotel después de las 20:00, debes ponerte en contacto con el "
                                        + "establecimiento. La llegada tardía no está garantizada.",
                                "If you arrive at the hotel after 20:00, you must contact the establishment. "
                                        + "Late arrival is not guaranteed.",
                                53),
                        new AccommodationFact(
                                "free_adjacent_parking",
                                GuestInformationCategory.SERVICE,
                                AccommodationScope.BOTH,
                                "Aparcamiento",
                                "Parking",
                                "El hotel y los apartamentos disponen de aparcamiento gratuito anexo.",
                                "The hotel and the apartments provide free adjacent parking.",
                                61),
                        new AccommodationFact(
                                "hotel_transport",
                                GuestInformationCategory.TRANSPORT,
                                AccommodationScope.HOTEL,
                                "Transporte desde el hotel",
                                "Transport from the hotel",
                                "En el pueblo hay taxis y transporte público, incluidos trenes de vía estrecha "
                                        + "y buses de ALSA.",
                                "The village has taxis and public transport, including narrow-gauge trains "
                                        + "and ALSA buses.",
                                70)),
                List.of())));
        useCase = new AnswerKnowledgeQuestionUseCase(searchPort, chatModel, fallbackService, catalog);

        GuestReply hotelBreakfast = useCase.answer(
                "Does the hotel include homemade breakfast?", AccommodationId.HOTEL_RURAL, Locale.ENGLISH);
        GuestReply apartmentBreakfast = useCase.answer(
                "¿Los apartamentos incluyen desayuno?", AccommodationId.APARTAMENTOS, Locale.forLanguageTag("es"));
        GuestReply hotelSchedule = useCase.answer(
                "What are check-in and check-out times at the hotel?",
                AccommodationId.HOTEL_RURAL, Locale.ENGLISH);
        GuestReply apartmentSchedule = useCase.answer(
                "¿Cuál es el horario de entrada y salida de los apartamentos?",
                AccommodationId.APARTAMENTOS, Locale.forLanguageTag("es"));
        GuestReply lateArrival = useCase.answer(
                "What happens if I arrive after 20:00 at the hotel?",
                AccommodationId.HOTEL_RURAL, Locale.ENGLISH);
        GuestReply lateArrivalSpanish = useCase.answer(
                "¿Qué pasa si llego después de las 20:00 al hotel?",
                AccommodationId.HOTEL_RURAL, Locale.forLanguageTag("es"));
        GuestReply parking = useCase.answer(
                "¿Hay aparcamiento gratuito en los apartamentos?",
                AccommodationId.APARTAMENTOS, Locale.forLanguageTag("es"));
        GuestReply transport = useCase.answer(
                "What public transport is available near the hotel?",
                AccommodationId.HOTEL_RURAL, Locale.ENGLISH);

        assertThat(hotelBreakfast.answer()).contains("homemade breakfast", "not a buffet");
        assertThat(apartmentBreakfast.answer()).contains("no incluyen desayuno");
        assertThat(hotelSchedule.answer()).contains("15:00", "12:00");
        assertThat(apartmentSchedule.answer()).contains("17:00", "12:00");
        assertThat(lateArrival.answer()).contains("after 20:00", "not guaranteed")
                .doesNotContainIgnoringCase("guaranteed availability");
        assertThat(lateArrivalSpanish.answer()).contains("después de las 20:00", "no está garantizada");
        assertThat(parking.answer()).contains("aparcamiento gratuito anexo");
        assertThat(transport.answer()).contains("taxis", "narrow-gauge trains", "ALSA buses");
        assertThat(List.of(hotelBreakfast, apartmentBreakfast, hotelSchedule, apartmentSchedule,
                lateArrival, lateArrivalSpanish, parking, transport))
                .allSatisfy(reply -> assertThat(reply.grounded()).isTrue());
        org.mockito.Mockito.verifyNoInteractions(chatModel, searchPort);
    }

    @Test
    void answersAllHotelRestaurantRecommendationsWithStoredMetadata() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findGuestInformation(AccommodationId.HOTEL_RURAL))
                .thenReturn(Optional.of(new GuestInformationCatalog(
                        informationVersion(),
                        List.of(),
                        List.of(
                                recommendation("hotel_bar_la_central", "Bar La Central", 8, null),
                                recommendation("hotel_restaurante_la_moria", "Restaurante La Moría", 8, null),
                                recommendation("hotel_terraza_san_jorge", "Terraza del San Jorge", 8, null),
                                recommendation("hotel_bar_la_caverna", "Bar La Caverna", 8, null),
                                recommendation("hotel_micro_llagar_cuchareru",
                                        "Tienda Micro-Llagar El Cuchareru", 8,
                                        RecommendationLabel.HOTEL_RECOMMENDATION)))));
        useCase = new AnswerKnowledgeQuestionUseCase(searchPort, chatModel, fallbackService, catalog);

        GuestReply reply = useCase.answer(
                "¿Dónde puedo cenar cerca del hotel?",
                AccommodationId.HOTEL_RURAL,
                Locale.forLanguageTag("es"));

        assertThat(reply.answer()).contains(
                "Bar La Central", "Restaurante La Moría", "Terraza del San Jorge",
                "Bar La Caverna", "Tienda Micro-Llagar El Cuchareru",
                "recomendación del hotel", "8 minutos andando");
        GuestReply englishReply = useCase.answer(
                "Where can I eat near the hotel?",
                AccommodationId.HOTEL_RURAL,
                Locale.ENGLISH);

        assertThat(englishReply.answer()).contains(
                "Bar La Central", "Tienda Micro-Llagar El Cuchareru",
                "hotel recommendation", "8-minute walk");
        assertThat(reply.sources()).extracting(SourceAttribution::type)
                .containsExactly(SourceType.PROPERTY_CATALOG);
        org.mockito.Mockito.verifyNoInteractions(chatModel, searchPort);
    }

    @Test
    void fallsBackWhenTheRequestedCatalogFactIsAbsent() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findGuestInformation(AccommodationId.HOTEL_RURAL))
                .thenReturn(Optional.of(new GuestInformationCatalog(
                        informationVersion(),
                        List.of(new AccommodationFact(
                                "hotel_breakfast",
                                GuestInformationCategory.SERVICE,
                                AccommodationScope.HOTEL,
                                "Desayuno del hotel",
                                "Hotel breakfast",
                                "El hotel incluye desayuno casero; no es buffet.",
                                "The hotel includes homemade breakfast; it is not a buffet.",
                                50)),
                        List.of())));
        useCase = new AnswerKnowledgeQuestionUseCase(searchPort, chatModel, fallbackService, catalog);

        GuestReply reply = useCase.answer(
                "¿Tiene piscina el hotel?", AccommodationId.HOTEL_RURAL, Locale.forLanguageTag("es"));

        assertThat(reply.fallback()).isTrue();
        assertThat(reply.grounded()).isFalse();
        assertThat(reply.answer()).contains("No podemos confirmar");
        org.mockito.Mockito.verifyNoInteractions(chatModel);
    }

    @Test
    void answersApartmentRestaurantRecommendationsWithoutMixingHotelPlaces() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findGuestInformation(AccommodationId.APARTAMENTOS))
                .thenReturn(Optional.of(new GuestInformationCatalog(
                        informationVersion(),
                        List.of(),
                        List.of(
                                new NearbyRecommendation(
                                        "apartments_restaurante_la_puente",
                                        AccommodationId.APARTAMENTOS,
                                        RecommendationKind.RESTAURANT,
                                        "Restaurante La Puente",
                                        "Restaurante cercano para comer o cenar.",
                                        "A nearby restaurant for lunch or dinner.",
                                        null,
                                        RecommendationLabel.SPECIAL_RECOMMENDATION,
                                        null,
                                        20),
                                new NearbyRecommendation(
                                        "hotel_bar_la_central",
                                        AccommodationId.HOTEL_RURAL,
                                        RecommendationKind.RESTAURANT,
                                        "Bar La Central",
                                        "Hotel-only place.",
                                        "Hotel-only place.",
                                        8,
                                        null,
                                        null,
                                        10)))));
        useCase = new AnswerKnowledgeQuestionUseCase(searchPort, chatModel, fallbackService, catalog);

        GuestReply reply = useCase.answer(
                "¿Dónde puedo cenar cerca de los apartamentos?",
                AccommodationId.APARTAMENTOS,
                Locale.forLanguageTag("es"));

        assertThat(reply.answer()).contains("Restaurante La Puente", "recomendación especial")
                .doesNotContain("Bar La Central");
        assertThat(reply.sources()).extracting(SourceAttribution::type)
                .containsExactly(SourceType.PROPERTY_CATALOG);
        org.mockito.Mockito.verifyNoInteractions(chatModel, searchPort);
    }

    @Test
    void answersApartmentCheckInInEnglishWithExactCatalogTime() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findGuestInformation(AccommodationId.APARTAMENTOS))
                .thenReturn(Optional.of(new GuestInformationCatalog(
                        informationVersion(),
                        List.of(
                                new AccommodationFact(
                                        "apartments_check_in",
                                        GuestInformationCategory.SCHEDULE,
                                        AccommodationScope.APARTMENTS,
                                        "Entrada en los apartamentos",
                                        "Apartments check-in",
                                        "La hora de llegada en los apartamentos es a las 17:00.",
                                        "Apartments check-in is at 17:00.",
                                        42),
                                new AccommodationFact(
                                        "apartments_check_out",
                                        GuestInformationCategory.SCHEDULE,
                                        AccommodationScope.APARTMENTS,
                                        "Salida de los apartamentos",
                                        "Apartments check-out",
                                        "La hora de salida en los apartamentos es a las 12:00.",
                                        "Apartments check-out is at 12:00.",
                                        43)),
                        List.of())));
        useCase = new AnswerKnowledgeQuestionUseCase(searchPort, chatModel, fallbackService, catalog);

        GuestReply reply = useCase.answer(
                "What time is check-in for the apartments?",
                AccommodationId.APARTAMENTOS,
                Locale.ENGLISH);

        assertThat(reply.answer()).isEqualTo("Apartments check-in: Apartments check-in is at 17:00.");
        assertThat(reply.grounded()).isTrue();
        org.mockito.Mockito.verifyNoInteractions(chatModel, searchPort);
    }

    @Test
    void doesNotConfirmUnsupportedPetWeight() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findGuestInformation(AccommodationId.APARTAMENTOS))
                .thenReturn(Optional.of(new GuestInformationCatalog(
                        informationVersion(),
                        List.of(new AccommodationFact(
                                "apartments_pets",
                                GuestInformationCategory.POLICY,
                                AccommodationScope.APARTMENTS,
                                "Mascotas en los apartamentos",
                                "Pets in the apartments",
                                "En los apartamentos se admite una mascota pequeña de menos de 7 kg.",
                                "The apartments allow one small pet weighing less than 7 kg.",
                                21)),
                        List.of())));
        useCase = new AnswerKnowledgeQuestionUseCase(searchPort, chatModel, fallbackService, catalog);

        GuestReply reply = useCase.answer(
                "¿Se admite una mascota de 7 kg?",
                AccommodationId.APARTAMENTOS,
                Locale.forLanguageTag("es"));

        assertThat(reply.fallback()).isTrue();
        assertThat(reply.answer()).contains("No podemos confirmar");
        org.mockito.Mockito.verifyNoInteractions(chatModel, searchPort);
    }

    private InformationVersion informationVersion() {
        return new InformationVersion(
                1,
                "2.0.0",
                InformationVersion.Status.PUBLISHED,
                Instant.parse("2026-12-27T12:00:00Z"));
    }

    private NearbyRecommendation recommendation(
            String key,
            String name,
            Integer walkingMinutes,
            RecommendationLabel label) {
        return new NearbyRecommendation(
                key,
                AccommodationId.HOTEL_RURAL,
                RecommendationKind.RESTAURANT,
                name,
                "Recomendación cercana.",
                "A nearby recommendation.",
                walkingMinutes,
                label,
                null,
                10);
    }
}
