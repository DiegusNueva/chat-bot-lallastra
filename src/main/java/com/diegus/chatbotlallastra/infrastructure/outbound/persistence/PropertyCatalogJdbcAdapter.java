package com.diegus.chatbotlallastra.infrastructure.outbound.persistence;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.CatalogAccommodation;
import com.diegus.chatbotlallastra.domain.model.CatalogApartment;
import com.diegus.chatbotlallastra.domain.model.CatalogRoom;
import com.diegus.chatbotlallastra.domain.model.CatalogSeason;
import com.diegus.chatbotlallastra.domain.model.SeasonalApartmentRate;
import com.diegus.chatbotlallastra.domain.model.SeasonalRoomRate;
import com.diegus.chatbotlallastra.domain.port.out.PropertyCatalogPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public final class PropertyCatalogJdbcAdapter implements PropertyCatalogPort {
    private static final String HOTEL_ACCOMMODATION = "HOTEL_RURAL";
    private static final String APARTMENTS_ACCOMMODATION = "APARTAMENTOS";

    private final JdbcTemplate jdbcTemplate;

    public PropertyCatalogJdbcAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<CatalogAccommodation> findAccommodation(AccommodationId accommodation) {
        if (accommodation == null) {
            return Optional.empty();
        }
        String type = accommodation == AccommodationId.HOTEL_RURAL
                ? HOTEL_ACCOMMODATION : APARTMENTS_ACCOMMODATION;
        return jdbcTemplate.query("""
                SELECT id, nombre, descripcion
                FROM alojamiento
                WHERE tipo = ?
                """, (rs, rowNum) -> new CatalogAccommodation(
                rs.getInt("id"),
                accommodation,
                rs.getString("nombre"),
                rs.getString("descripcion")), type).stream().findFirst();
    }

    @Override
    public List<CatalogRoom> findRooms(AccommodationId accommodation) {
        if (accommodation != AccommodationId.HOTEL_RURAL) {
            return List.of();
        }
        List<RoomRow> rows = jdbcTemplate.query("""
                SELECT h.id, h.nombre, h.disponible, h.tipo, h.permite_cama_supletoria,
                       p.temporada, p.precio_base, p.cama_supletoria
                FROM habitacion h
                LEFT JOIN precio_habitacion p ON p.habitacion_id = h.id
                ORDER BY h.id, p.temporada
                """, (rs, rowNum) -> new RoomRow(rs.getInt("id"), rs.getString("nombre"),
                        rs.getBoolean("disponible"), rs.getString("tipo"),
                        rs.getBoolean("permite_cama_supletoria"), rs.getString("temporada"),
                        rs.getBigDecimal("precio_base"),
                        rs.getBigDecimal("cama_supletoria")));
        Map<Integer, CatalogRoom> grouped = new LinkedHashMap<>();
        for (RoomRow row : rows) {
            CatalogRoom current = grouped.computeIfAbsent(row.id(),
                    ignored -> new CatalogRoom(row.id(), row.name(), row.available(), row.type(),
                            row.permitsExtraBed(), List.of()));
            if (row.season() != null) {
                List<SeasonalRoomRate> rates = new ArrayList<>(current.rates());
                rates.add(new SeasonalRoomRate(CatalogSeason.valueOf(row.season()),
                        row.basePrice(), row.extraBedSupplement()));
                grouped.put(row.id(), new CatalogRoom(current.id(), current.name(),
                        current.listedAsAvailable(), current.type(), current.permitsExtraBed(), rates));
            }
        }
        return List.copyOf(grouped.values());
    }

    @Override
    public List<CatalogApartment> findApartments(AccommodationId accommodation) {
        if (accommodation != AccommodationId.APARTAMENTOS) {
            return List.of();
        }
        List<ApartmentRow> rows = jdbcTemplate.query("""
                SELECT a.id, aloj.nombre, a.capacidad, a.incremento_cuatro_personas,
                       a.permite_cama_supletoria, p.temporada, p.precio_noche
                FROM apartamento a
                JOIN alojamiento aloj ON aloj.id = a.id
                LEFT JOIN precio_apartamento p ON p.apartamento_id = a.id
                ORDER BY a.id, p.temporada
                """, (rs, rowNum) -> new ApartmentRow(rs.getInt("id"), rs.getString("nombre"),
                        rs.getInt("capacidad"), rs.getBigDecimal("incremento_cuatro_personas"),
                        rs.getBoolean("permite_cama_supletoria"), rs.getString("temporada"),
                        rs.getBigDecimal("precio_noche")));
        Map<Integer, CatalogApartment> apartments = new LinkedHashMap<>();
        for (ApartmentRow row : rows) {
            CatalogApartment current = apartments.computeIfAbsent(row.id(), ignored ->
                    new CatalogApartment(row.id(), row.name(), row.capacity(), row.fourGuestSupplement(),
                            row.permitsExtraBed(), List.of()));
            if (row.season() != null) {
                List<SeasonalApartmentRate> rates = new ArrayList<>(current.rates());
                rates.add(new SeasonalApartmentRate(CatalogSeason.valueOf(row.season()),
                        row.nightlyPrice()));
                apartments.put(row.id(), new CatalogApartment(current.id(), current.name(),
                        current.capacity(), current.fourGuestSupplement(), current.permitsExtraBed(), rates));
            }
        }
        return List.copyOf(apartments.values());
    }

    private record RoomRow(
            int id,
            String name,
            boolean available,
            String type,
            boolean permitsExtraBed,
            String season,
            java.math.BigDecimal basePrice,
            java.math.BigDecimal extraBedSupplement) {
    }

    private record ApartmentRow(
            int id,
            String name,
            int capacity,
            java.math.BigDecimal fourGuestSupplement,
            boolean permitsExtraBed,
            String season,
            java.math.BigDecimal nightlyPrice) {
    }
}
