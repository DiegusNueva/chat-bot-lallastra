package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.AccommodationFact;
import com.diegus.chatbotlallastra.domain.model.AccommodationScope;
import com.diegus.chatbotlallastra.domain.model.CatalogApartment;
import com.diegus.chatbotlallastra.domain.model.CatalogSeason;
import com.diegus.chatbotlallastra.domain.model.GuestInformationCatalog;
import com.diegus.chatbotlallastra.domain.model.GuestInformationCategory;
import com.diegus.chatbotlallastra.domain.model.InformationVersion;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.port.out.PropertyCatalogPort;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PriceCalculationUseCaseTest {
    @Test
    void calculatesFourteenNightsWithAndWithoutVatFromTheCatalogSeason() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findApartments(AccommodationId.APARTAMENTOS)).thenReturn(List.of(
                new CatalogApartment(
                        3,
                        "La Aldea",
                        4,
                        new BigDecimal("20.00"),
                        true,
                        List.of(new com.diegus.chatbotlallastra.domain.model.SeasonalApartmentRate(
                                CatalogSeason.ESPECIAL, new BigDecimal("130.00"))))));
        when(catalog.findRooms(AccommodationId.HOTEL_RURAL)).thenReturn(List.of());
        when(catalog.findSeason(any(LocalDate.class))).thenReturn(Optional.of(CatalogSeason.ESPECIAL));

        var reply = new PriceCalculationUseCase(catalog, new BigDecimal("0.10")).answer(
                "Quiero saber el precio de La Aldea",
                AccommodationId.HOTEL_RURAL,
                LocalDate.of(2027, 8, 10),
                LocalDate.of(2027, 8, 24),
                null,
                List.of(),
                Locale.forLanguageTag("es"));

        assertThat(reply).isPresent();
        assertThat(reply.orElseThrow().answer()).contains(
                "14 noches",
                "1.820,00 €",
                "Total sin IVA: 1.820,00 €",
                "IVA (10%): 182,00 €",
                "Precio final con IVA: 2.002,00 €");
        assertThat(reply.orElseThrow().sources())
                .extracting(SourceAttribution::type)
                .containsExactly(com.diegus.chatbotlallastra.domain.model.SourceType.PROPERTY_CATALOG);
        assertThat(reply.orElseThrow().grounded()).isTrue();
    }

    @Test
    void doesNotProduceAQuoteWithoutAStayPeriod() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);

        assertThat(new PriceCalculationUseCase(catalog, new BigDecimal("0.10")).answer(
                "¿Cuál es el precio?",
                AccommodationId.APARTAMENTOS,
                null,
                null,
                null,
                List.of(),
                Locale.forLanguageTag("es"))).isEmpty();
    }

    @Test
    void leavesMinimumStayPolicyQuestionsForTheGuestInformationFlow() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);

        assertThat(new PriceCalculationUseCase(catalog, new BigDecimal("0.10")).answer(
                "¿Cuál es la estancia mínima de 4 noches en temporada alta?",
                AccommodationId.HOTEL_RURAL,
                null,
                null,
                null,
                List.of(),
                Locale.forLanguageTag("es"))).isEmpty();
    }

    @Test
    void calculatesApartmentExtraBedAndVatForTwoAdults() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findApartments(AccommodationId.APARTAMENTOS)).thenReturn(List.of(
                new CatalogApartment(
                        3,
                        "La Aldea",
                        4,
                        new BigDecimal("20.00"),
                        true,
                        List.of(new com.diegus.chatbotlallastra.domain.model.SeasonalApartmentRate(
                                CatalogSeason.ESPECIAL,
                                new BigDecimal("130.00"),
                                new BigDecimal("20.00"))))));
        when(catalog.findRooms(AccommodationId.HOTEL_RURAL)).thenReturn(List.of());
        when(catalog.findSeason(any(LocalDate.class))).thenReturn(Optional.of(CatalogSeason.ESPECIAL));

        var reply = new PriceCalculationUseCase(catalog, new BigDecimal("0.10")).answer(
                "Queremos ir a un apartamento mi mujer y yo del 3 de agosto al 17 con una cama supletoria",
                AccommodationId.APARTAMENTOS,
                LocalDate.of(2027, 8, 3),
                LocalDate.of(2027, 8, 17),
                2,
                List.of(),
                true,
                Locale.forLanguageTag("es"));

        assertThat(reply).isPresent();
        assertThat(reply.orElseThrow().answer()).contains(
                "14 noches",
                "130,00 €/noche",
                "Suplemento de cama supletoria",
                "20,00 €/noche",
                "280,00 €",
                "Total sin IVA: 2.100,00 €",
                "IVA (10%): 210,00 €",
                "Precio final con IVA: 2.310,00 €");
    }

    @Test
    void rejectsAnExtraBedWhenTheApartmentDoesNotPermitIt() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findApartments(AccommodationId.APARTAMENTOS)).thenReturn(List.of(
                new CatalogApartment(
                        3,
                        "La Aldea",
                        4,
                        new BigDecimal("20.00"),
                        false,
                        List.of(new com.diegus.chatbotlallastra.domain.model.SeasonalApartmentRate(
                                CatalogSeason.ESPECIAL,
                                new BigDecimal("130.00"),
                                new BigDecimal("20.00"))))));
        when(catalog.findRooms(AccommodationId.HOTEL_RURAL)).thenReturn(List.of());

        assertThat(new PriceCalculationUseCase(catalog, new BigDecimal("0.10")).answer(
                "Precio de La Aldea con cama supletoria",
                AccommodationId.APARTAMENTOS,
                LocalDate.of(2027, 8, 3),
                LocalDate.of(2027, 8, 17),
                2,
                List.of(),
                true,
                Locale.forLanguageTag("es"))).isEmpty();
    }

    @Test
    void calculatesRoomDurationFromDatesAndConfiguredSeasonIncludesFinalVat() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findApartments(AccommodationId.APARTAMENTOS)).thenReturn(List.of());
        when(catalog.findRooms(AccommodationId.HOTEL_RURAL)).thenReturn(List.of(
                new com.diegus.chatbotlallastra.domain.model.CatalogRoom(
                        104,
                        "Amarilla",
                        true,
                        "Doble",
                        true,
                        List.of(new com.diegus.chatbotlallastra.domain.model.SeasonalRoomRate(
                                CatalogSeason.ALTA,
                                new BigDecimal("90.00"),
                                new BigDecimal("25.00"))))));
        when(catalog.findSeason(any(LocalDate.class))).thenReturn(Optional.of(CatalogSeason.ALTA));

        var reply = new PriceCalculationUseCase(catalog, new BigDecimal("0.10")).answer(
                "Quiero saber cuánto me cuestan 3 noches con una supletoria "
                        + "en la habitación amarilla",
                AccommodationId.HOTEL_RURAL,
                LocalDate.of(2027, 8, 10),
                LocalDate.of(2027, 8, 13),
                null,
                List.of(),
                Locale.forLanguageTag("es"));

        assertThat(reply).isPresent();
        assertThat(reply.orElseThrow().answer()).contains(
                "3 noches",
                "90,00 €/noche",
                "25,00 €/noche",
                "Total sin IVA: 345,00 €",
                "IVA (10%): 34,50 €",
                "Precio final con IVA: 379,50 €");
    }

    @Test
    void explainsThatDatesAreRequiredForDurationOnlyPriceQuestions() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findGuestInformation(AccommodationId.HOTEL_RURAL)).thenReturn(Optional.empty());

        var reply = new PriceCalculationUseCase(catalog, new BigDecimal("0.10")).answer(
                "Quiero saber cuánto me cuestan 3 noches en temporada alta con una supletoria "
                        + "en la habitación amarilla",
                AccommodationId.HOTEL_RURAL,
                null,
                null,
                null,
                List.of(),
                Locale.forLanguageTag("es"));

        assertThat(reply).isPresent();
        assertThat(reply.orElseThrow().answer())
                .contains("fechas de entrada y salida", "calculará automáticamente")
                .doesNotContain("Total sin IVA");
    }

    @Test
    void warnsWhenAHighSeasonDurationIsShorterThanTheCatalogMinimum() {
        PropertyCatalogPort catalog = mock(PropertyCatalogPort.class);
        when(catalog.findApartments(AccommodationId.APARTAMENTOS)).thenReturn(List.of());
        when(catalog.findRooms(AccommodationId.HOTEL_RURAL)).thenReturn(List.of(
                new com.diegus.chatbotlallastra.domain.model.CatalogRoom(
                        104,
                        "Amarilla",
                        true,
                        "Doble",
                        true,
                        List.of(new com.diegus.chatbotlallastra.domain.model.SeasonalRoomRate(
                                CatalogSeason.ALTA,
                                new BigDecimal("90.00"),
                                new BigDecimal("25.00"))))));
        when(catalog.findGuestInformation(AccommodationId.HOTEL_RURAL)).thenReturn(
                Optional.of(new GuestInformationCatalog(
                        new InformationVersion(
                                1,
                                "2.0.0",
                                InformationVersion.Status.PUBLISHED,
                                Instant.parse("2026-01-01T00:00:00Z")),
                        List.of(new AccommodationFact(
                                "minimum_stay_high_season",
                                GuestInformationCategory.POLICY,
                                AccommodationScope.BOTH,
                                "Estancia mínima",
                                "Minimum stay",
                                "La estancia mínima en temporada alta es de 4 noches.",
                                "The minimum stay in high season is 4 nights.",
                                1)),
                        List.of())));
        when(catalog.findSeason(any(LocalDate.class))).thenReturn(Optional.of(CatalogSeason.ALTA));

        var reply = new PriceCalculationUseCase(catalog, new BigDecimal("0.10")).answer(
                "Quiero saber cuánto me cuestan 3 noches con una supletoria "
                        + "en la habitación amarilla",
                AccommodationId.HOTEL_RURAL,
                LocalDate.of(2027, 8, 10),
                LocalDate.of(2027, 8, 13),
                null,
                List.of(),
                Locale.forLanguageTag("es"));

        assertThat(reply).isPresent();
        assertThat(reply.orElseThrow().answer())
                .contains("3 noches no cumpliría esa condición");
    }
}
