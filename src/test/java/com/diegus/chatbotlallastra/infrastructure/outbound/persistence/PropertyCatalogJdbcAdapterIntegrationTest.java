package com.diegus.chatbotlallastra.infrastructure.outbound.persistence;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.ReservationChannel;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
class PropertyCatalogJdbcAdapterIntegrationTest {
    @Container
    private static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17");

    private static JdbcTemplate jdbcTemplate;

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

    @Test
    void migrationKeepsExistingVersionsAndRemovesRetiredCatalogUnits() {
        assertThat(jdbcTemplate.queryForList("""
                SELECT version
                FROM flyway_schema_history
                WHERE version IN ('5', '6', '7', '8', '9', '10', '11', '12', '13', '14')
                ORDER BY CAST(version AS INTEGER)
                """, String.class)).containsExactly(
                "5", "6", "7", "8", "9", "10", "11", "12", "13", "14");

        PropertyCatalogJdbcAdapter adapter = new PropertyCatalogJdbcAdapter(jdbcTemplate);
        var rooms = adapter.findRooms(AccommodationId.HOTEL_RURAL);
        assertThat(rooms).extracting(room -> room.name()).doesNotContain("Rosa");
        var azul = rooms.stream().filter(room -> room.name().equals("Azul")).findFirst().orElseThrow();
        var ducha = rooms.stream().filter(room -> room.name().equals("Ducha")).findFirst().orElseThrow();
        var hidro = rooms.stream().filter(room -> room.name().equals("Hidro")).findFirst().orElseThrow();

        assertThat(azul.listedAsAvailable()).isTrue();
        assertThat(azul.rates()).hasSize(4);
        assertThat(azul.configurations()).hasSize(2);
        assertThat(ducha.configurations())
                .anySatisfy(configuration -> assertThat(configuration.extraBed()).isTrue());
        assertThat(hidro.channelPolicies())
                .anySatisfy(policy -> {
                    assertThat(policy.channel()).isEqualTo(ReservationChannel.DIRECT);
                    assertThat(policy.reservable()).isTrue();
                });

        var apartments = adapter.findApartments(AccommodationId.APARTAMENTOS);
        assertThat(apartments).extracting(apartment -> apartment.name()).doesNotContain("Golpeceri");
        var laAldea = apartments.stream()
                .filter(apartment -> apartment.name().equals("La Aldea"))
                .findFirst()
                .orElseThrow();
        var laAldeaSpecialRate = laAldea.rates().stream()
                .filter(rate -> rate.season().name().equals("ESPECIAL"))
                .findFirst()
                .orElseThrow();
        assertThat(laAldeaSpecialRate.extraBedSupplement()).isEqualByComparingTo("20.00");
        var elCorral = apartments.stream()
                .filter(apartment -> apartment.name().equals("El Corral"))
                .findFirst()
                .orElseThrow();
        assertThat(elCorral.capacity()).isEqualTo(4);

        var hotelInformation = adapter.findGuestInformation(AccommodationId.HOTEL_RURAL).orElseThrow();
        assertThat(hotelInformation.version().version()).isEqualTo("2.0.0");
        assertThat(hotelInformation.facts())
                .extracting(fact -> fact.key())
                .contains("minimum_stay_high_season", "hotel_pets", "hotel_late_arrival",
                        "hotel_transport", "fiber_optic_internet", "free_adjacent_parking",
                        "smoking_policy")
                .doesNotContain("apartments_pets", "apartments_key_box");
        assertThat(hotelInformation.facts())
                .anySatisfy(fact -> {
                    assertThat(fact.key()).isEqualTo("smoking_policy");
                    assertThat(fact.content(java.util.Locale.forLanguageTag("es")))
                            .contains("terraza exterior");
                });
        assertThat(hotelInformation.recommendations())
                .hasSize(6)
                .allSatisfy(recommendation ->
                        assertThat(recommendation.accommodation()).isEqualTo(AccommodationId.HOTEL_RURAL));
        assertThat(hotelInformation.recommendations())
                .anySatisfy(recommendation -> {
                    assertThat(recommendation.name()).isEqualTo("Tienda Micro-Llagar El Cuchareru");
                    assertThat(recommendation.walkingMinutes()).isEqualTo(8);
                    assertThat(recommendation.label()).isNotNull();
                });

        var apartmentInformation = adapter.findGuestInformation(AccommodationId.APARTAMENTOS).orElseThrow();
        assertThat(apartmentInformation.version().version()).isEqualTo("2.0.0");
        assertThat(apartmentInformation.facts())
                .extracting(fact -> fact.key())
                .contains("minimum_stay_high_season", "apartments_pets", "apartments_key_box",
                        "apartments_bufones", "fiber_optic_internet", "free_adjacent_parking",
                        "smoking_policy")
                .doesNotContain("hotel_pets", "hotel_late_arrival");
        assertThat(apartmentInformation.recommendations())
                .hasSize(7)
                .allSatisfy(recommendation ->
                        assertThat(recommendation.accommodation()).isEqualTo(AccommodationId.APARTAMENTOS));
        assertThat(apartmentInformation.recommendations())
                .anySatisfy(recommendation -> {
                    assertThat(recommendation.name()).isEqualTo("Restaurante La Puente");
                    assertThat(recommendation.label()).isNotNull();
                })
                .anySatisfy(recommendation -> {
                    assertThat(recommendation.name()).isEqualTo("Los Bufones de Pría");
                    assertThat(recommendation.locationContext()).isEqualTo("Garaña de Pría");
                });

        var restartedAdapter = new PropertyCatalogJdbcAdapter(jdbcTemplate);
        assertThat(restartedAdapter.findGuestInformation(AccommodationId.APARTAMENTOS))
                .contains(apartmentInformation);
    }
}
