package com.diegus.chatbotlallastra.infrastructure.outbound.persistence;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.CatalogSeason;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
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
    void doesNotReadApartmentsForTheHotelAccommodation() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

        assertThat(new PropertyCatalogJdbcAdapter(jdbcTemplate)
                .findApartments(AccommodationId.HOTEL_RURAL)).isEmpty();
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
}
