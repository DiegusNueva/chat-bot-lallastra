package com.diegus.chatbotlallastra.infrastructure.outbound.persistence;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.GuestInformationCategory;
import com.diegus.chatbotlallastra.domain.model.CatalogSeason;
import com.diegus.chatbotlallastra.domain.model.RecommendationKind;
import com.diegus.chatbotlallastra.domain.model.ReservationChannel;
import com.diegus.chatbotlallastra.domain.model.ReservationChannelPolicy;
import com.diegus.chatbotlallastra.domain.model.RoomConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.sql.Timestamp;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PropertyCatalogAdapterTest {
    @Test
    void mapsRoomRatesWithoutTurningStaticCatalogStatusIntoAvailability() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<Object>>any()))
                .thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.contains("configuracion_habitacion")
                    || sql.contains("politica_canal_habitacion")) {
                return List.of();
            }
            RowMapper<?> mapper = invocation.getArgument(1);
            return List.of(mapRoomRow(mapper));
        });

        var rooms = new PropertyCatalogJdbcAdapter(jdbcTemplate).findRooms(AccommodationId.HOTEL_RURAL);

        assertThat(rooms).singleElement().satisfies(room -> {
            assertThat(room.name()).isEqualTo("Azul");
            assertThat(room.listedAsAvailable()).isTrue();
            assertThat(room.rates()).singleElement().satisfies(rate -> {
                assertThat(rate.season()).isEqualTo(CatalogSeason.ALTA);
                assertThat(rate.basePrice()).isEqualByComparingTo("110.00");
                assertThat(rate.extraBedSupplement()).isEqualByComparingTo("25.00");
            });
        });
    }

    @Test
    void mapsRoomConfigurationsAndChannelPoliciesInStableOrder() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<Object>>any()))
                .thenAnswer(invocation -> {
                    String sql = invocation.getArgument(0);
                    RowMapper<?> mapper = invocation.getArgument(1);
                    if (sql.contains("configuracion_habitacion")) {
                        return List.of(mapConfigurationRow(mapper, "CATALOG", "DOBLE", 1, 150, 2, false));
                    }
                    if (sql.contains("politica_canal_habitacion")) {
                        return List.of(mapPolicyRow(mapper, "BOOKING", true, null));
                    }
                    return List.of(mapRoomRow(mapper));
                });

        var room = new PropertyCatalogJdbcAdapter(jdbcTemplate)
                .findRooms(AccommodationId.HOTEL_RURAL)
                .getFirst();

        assertThat(room.configurations()).containsExactly(
                new RoomConfiguration("CATALOG", "DOBLE", 1, 150, 2, false));
        assertThat(room.channelPolicies()).containsExactly(
                new ReservationChannelPolicy(ReservationChannel.BOOKING, true, null));
    }

    @Test
    void doesNotReadApartmentsForTheHotelAccommodation() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

        assertThat(new PropertyCatalogJdbcAdapter(jdbcTemplate)
                .findApartments(AccommodationId.HOTEL_RURAL)).isEmpty();
    }

    @Test
    void mapsConfiguredSeasonBoundaries() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.contains("temporada_catalogo"),
                org.mockito.ArgumentMatchers.<RowMapper<Object>>any()))
                .thenAnswer(invocation -> {
                    RowMapper<?> mapper = invocation.getArgument(1);
                    ResultSet resultSet = mock(ResultSet.class);
                    when(resultSet.getString("nombre")).thenReturn("ESPECIAL");
                    when(resultSet.getInt("inicio_mes")).thenReturn(7);
                    when(resultSet.getInt("inicio_dia")).thenReturn(15);
                    when(resultSet.getInt("fin_mes")).thenReturn(8);
                    when(resultSet.getInt("fin_dia")).thenReturn(31);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        PropertyCatalogJdbcAdapter adapter = new PropertyCatalogJdbcAdapter(jdbcTemplate);

        assertThat(adapter.findSeason(LocalDate.of(2027, 7, 15))).contains(CatalogSeason.ESPECIAL);
        assertThat(adapter.findSeason(LocalDate.of(2027, 8, 31))).contains(CatalogSeason.ESPECIAL);
        assertThat(adapter.findSeason(LocalDate.of(2027, 9, 1))).isEmpty();
    }

    @Test
    void mapsPublishedGuestInformationAndKeepsRecommendationScope() throws SQLException {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.contains("guest_information_version"),
                org.mockito.ArgumentMatchers.<RowMapper<Object>>any()))
                .thenAnswer(invocation -> {
                    RowMapper<?> mapper = invocation.getArgument(1);
                    ResultSet resultSet = mock(ResultSet.class);
                    when(resultSet.getLong("id")).thenReturn(1L);
                    when(resultSet.getString("version")).thenReturn("2.0.0");
                    when(resultSet.getString("status")).thenReturn("PUBLISHED");
                    when(resultSet.getTimestamp("published_at"))
                            .thenReturn(Timestamp.from(Instant.parse("2026-12-27T12:00:00Z")));
                    return List.of(mapper.mapRow(resultSet, 0));
                });
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.contains("accommodation_fact"),
                org.mockito.ArgumentMatchers.<RowMapper<Object>>any(),
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq("HOTEL")))
                .thenAnswer(invocation -> {
                    RowMapper<?> mapper = invocation.getArgument(1);
                    ResultSet resultSet = mock(ResultSet.class);
                    when(resultSet.getString("fact_key")).thenReturn("hotel_pets");
                    when(resultSet.getString("category")).thenReturn("POLICY");
                    when(resultSet.getString("accommodation_scope")).thenReturn("HOTEL");
                    when(resultSet.getString("title_es")).thenReturn("Mascotas en el hotel");
                    when(resultSet.getString("title_en")).thenReturn("Pets at the hotel");
                    when(resultSet.getString("content_es"))
                            .thenReturn("En el hotel no se admiten mascotas.");
                    when(resultSet.getString("content_en")).thenReturn("The hotel does not allow pets.");
                    when(resultSet.getInt("sort_order")).thenReturn(20);
                    return List.of(mapper.mapRow(resultSet, 0));
                });
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.contains("nearby_recommendation"),
                org.mockito.ArgumentMatchers.<RowMapper<Object>>any(),
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq("HOTEL")))
                .thenAnswer(invocation -> {
                    RowMapper<?> mapper = invocation.getArgument(1);
                    ResultSet resultSet = mock(ResultSet.class);
                    when(resultSet.getString("recommendation_key")).thenReturn("hotel_cuevas_del_mar");
                    when(resultSet.getString("accommodation_scope")).thenReturn("HOTEL");
                    when(resultSet.getString("kind")).thenReturn("BEACH");
                    when(resultSet.getString("name")).thenReturn("Cuevas del Mar");
                    when(resultSet.getString("description_es")).thenReturn("Playa cercana al hotel.");
                    when(resultSet.getString("description_en")).thenReturn("A beach near the hotel.");
                    when(resultSet.getObject("walking_minutes")).thenReturn(null);
                    when(resultSet.getString("recommendation_label")).thenReturn(null);
                    when(resultSet.getString("location_context")).thenReturn(null);
                    when(resultSet.getInt("sort_order")).thenReturn(30);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        var catalog = new PropertyCatalogJdbcAdapter(jdbcTemplate)
                .findGuestInformation(AccommodationId.HOTEL_RURAL)
                .orElseThrow();

        assertThat(catalog.version().version()).isEqualTo("2.0.0");
        assertThat(catalog.facts()).singleElement().satisfies(fact -> {
            assertThat(fact.category()).isEqualTo(GuestInformationCategory.POLICY);
            assertThat(fact.contentEs()).contains("no se admiten");
        });
        assertThat(catalog.recommendations()).singleElement().satisfies(recommendation -> {
            assertThat(recommendation.kind()).isEqualTo(RecommendationKind.BEACH);
            assertThat(recommendation.accommodation()).isEqualTo(AccommodationId.HOTEL_RURAL);
        });
    }

    private static Object mapRoomRow(
            RowMapper<?> mapper) throws SQLException {
        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getInt("id")).thenReturn(101);
        when(resultSet.getString("nombre")).thenReturn("Azul");
        when(resultSet.getBoolean("disponible")).thenReturn(true);
        when(resultSet.getString("tipo")).thenReturn("Doble");
        when(resultSet.getBoolean("permite_cama_supletoria")).thenReturn(true);
        when(resultSet.getString("temporada")).thenReturn("ALTA");
        when(resultSet.getBigDecimal("precio_base")).thenReturn(new BigDecimal("110.00"));
        when(resultSet.getBigDecimal("cama_supletoria")).thenReturn(new BigDecimal("25.00"));
        return mapper.mapRow(resultSet, 0);
    }

    private static Object mapConfigurationRow(
            RowMapper<?> mapper,
            String context,
            String mode,
            Integer bedCount,
            Integer bedWidth,
            int capacity,
            boolean extraBed) throws SQLException {
        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getInt("habitacion_id")).thenReturn(101);
        when(resultSet.getString("contexto")).thenReturn(context);
        when(resultSet.getString("modalidad")).thenReturn(mode);
        when(resultSet.getObject("numero_camas")).thenReturn(bedCount);
        when(resultSet.getObject("ancho_cama_cm")).thenReturn(bedWidth);
        when(resultSet.getInt("capacidad")).thenReturn(capacity);
        when(resultSet.getBoolean("cama_supletoria")).thenReturn(extraBed);
        return mapper.mapRow(resultSet, 0);
    }

    private static Object mapPolicyRow(
            RowMapper<?> mapper,
            String channel,
            boolean reservable,
            String reason) throws SQLException {
        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getInt("habitacion_id")).thenReturn(101);
        when(resultSet.getString("canal")).thenReturn(channel);
        when(resultSet.getBoolean("reservable")).thenReturn(reservable);
        when(resultSet.getString("motivo")).thenReturn(reason);
        return mapper.mapRow(resultSet, 0);
    }
}
