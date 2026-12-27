package com.diegus.chatbotlallastra.infrastructure.outbound.persistence;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PropertyCatalogJdbcAdapterTest {
    @Test
    void mapsApartmentSeasonalExtraBedAmountFromTheCatalogRow() throws SQLException {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.query(contains("FROM apartamento"), any(RowMapper.class)))
                .thenAnswer(invocation -> {
                    @SuppressWarnings("unchecked")
                    RowMapper<Object> mapper = (RowMapper<Object>) invocation.getArgument(1);
                    return List.of(mapper.mapRow(apartmentRow(), 0));
                });
        when(jdbcTemplate.query(contains("FROM politica_canal_apartamento"), any(RowMapper.class)))
                .thenReturn(List.of());

        var apartments = new PropertyCatalogJdbcAdapter(jdbcTemplate)
                .findApartments(AccommodationId.APARTAMENTOS);

        assertThat(apartments).hasSize(1);
        assertThat(apartments.getFirst().name()).isEqualTo("La Aldea");
        assertThat(apartments.getFirst().rates()).singleElement()
                .satisfies(rate -> {
                    assertThat(rate.nightlyPrice()).isEqualByComparingTo("130.00");
                    assertThat(rate.extraBedSupplement()).isEqualByComparingTo("20.00");
                });
    }

    private ResultSet apartmentRow() throws SQLException {
        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getInt("id")).thenReturn(3);
        when(resultSet.getString("nombre")).thenReturn("La Aldea");
        when(resultSet.getInt("capacidad")).thenReturn(4);
        when(resultSet.getBigDecimal("incremento_cuatro_personas"))
                .thenReturn(new BigDecimal("20.00"));
        when(resultSet.getBoolean("permite_cama_supletoria")).thenReturn(true);
        when(resultSet.getString("temporada")).thenReturn("ESPECIAL");
        when(resultSet.getBigDecimal("precio_noche")).thenReturn(new BigDecimal("130.00"));
        when(resultSet.getBigDecimal("cama_supletoria")).thenReturn(new BigDecimal("20.00"));
        return resultSet;
    }
}
