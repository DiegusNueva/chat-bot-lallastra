package com.diegus.chatbotlallastra.infrastructure.outbound.persistence;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.CatalogSeason;
import com.diegus.chatbotlallastra.domain.model.ReservationChannel;
import com.diegus.chatbotlallastra.domain.model.ReservationChannelPolicy;
import com.diegus.chatbotlallastra.domain.model.RoomConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.sql.ResultSet;
import java.sql.SQLException;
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
