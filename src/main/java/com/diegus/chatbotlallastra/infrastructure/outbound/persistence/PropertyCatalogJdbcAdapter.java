package com.diegus.chatbotlallastra.infrastructure.outbound.persistence;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.CatalogAccommodation;
import com.diegus.chatbotlallastra.domain.model.CatalogApartment;
import com.diegus.chatbotlallastra.domain.model.CatalogRoom;
import com.diegus.chatbotlallastra.domain.model.CatalogSeason;
import com.diegus.chatbotlallastra.domain.model.ReservationChannel;
import com.diegus.chatbotlallastra.domain.model.ReservationChannelPolicy;
import com.diegus.chatbotlallastra.domain.model.RoomConfiguration;
import com.diegus.chatbotlallastra.domain.model.SeasonalApartmentRate;
import com.diegus.chatbotlallastra.domain.model.SeasonalRoomRate;
import com.diegus.chatbotlallastra.domain.port.out.PropertyCatalogPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.MonthDay;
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
        Map<Integer, List<RoomConfiguration>> configurations = loadRoomConfigurations();
        Map<Integer, List<ReservationChannelPolicy>> policies = loadRoomPolicies();
        return grouped.values().stream()
                .map(room -> new CatalogRoom(
                        room.id(),
                        room.name(),
                        room.listedAsAvailable(),
                        room.type(),
                        room.permitsExtraBed(),
                        room.rates(),
                        configurations.getOrDefault(room.id(), List.of()),
                        policies.getOrDefault(room.id(), List.of())))
                .toList();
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
        Map<Integer, List<ReservationChannelPolicy>> policies = loadApartmentPolicies();
        return apartments.values().stream()
                .map(apartment -> new CatalogApartment(
                        apartment.id(),
                        apartment.name(),
                        apartment.capacity(),
                        apartment.fourGuestSupplement(),
                        apartment.permitsExtraBed(),
                        apartment.rates(),
                        policies.getOrDefault(apartment.id(), List.of())))
                .toList();
    }

    @Override
    public Optional<CatalogSeason> findSeason(LocalDate date) {
        if (date == null) {
            return Optional.empty();
        }
        MonthDay target = MonthDay.from(date);
        return jdbcTemplate.query("""
                SELECT nombre, inicio_mes, inicio_dia, fin_mes, fin_dia
                FROM temporada_catalogo
                WHERE inicio_mes IS NOT NULL
                ORDER BY nombre
                """, (rs, rowNum) -> new SeasonRow(
                CatalogSeason.valueOf(rs.getString("nombre")),
                MonthDay.of(rs.getInt("inicio_mes"), rs.getInt("inicio_dia")),
                MonthDay.of(rs.getInt("fin_mes"), rs.getInt("fin_dia"))))
                .stream()
                .filter(season -> contains(season.start(), season.end(), target))
                .map(SeasonRow::season)
                .findFirst();
    }

    private boolean contains(MonthDay start, MonthDay end, MonthDay target) {
        if (!start.isAfter(end)) {
            return !target.isBefore(start) && !target.isAfter(end);
        }
        return !target.isBefore(start) || !target.isAfter(end);
    }

    private Map<Integer, List<RoomConfiguration>> loadRoomConfigurations() {
        return jdbcTemplate.query("""
                SELECT habitacion_id, contexto, modalidad, numero_camas, ancho_cama_cm,
                       capacidad, cama_supletoria
                FROM configuracion_habitacion
                ORDER BY habitacion_id, contexto, orden
                """, (rs, rowNum) -> new RoomConfigurationRow(
                rs.getInt("habitacion_id"),
                new RoomConfiguration(
                        rs.getString("contexto"),
                        rs.getString("modalidad"),
                        (Integer) rs.getObject("numero_camas"),
                        (Integer) rs.getObject("ancho_cama_cm"),
                        rs.getInt("capacidad"),
                        rs.getBoolean("cama_supletoria"))))
                .stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        RoomConfigurationRow::roomId,
                        LinkedHashMap::new,
                        java.util.stream.Collectors.mapping(
                                RoomConfigurationRow::configuration,
                                java.util.stream.Collectors.toList())));
    }

    private Map<Integer, List<ReservationChannelPolicy>> loadRoomPolicies() {
        return jdbcTemplate.query("""
                SELECT habitacion_id, canal, reservable, motivo
                FROM politica_canal_habitacion
                ORDER BY habitacion_id, canal
                """, (rs, rowNum) -> new ChannelPolicyRow(
                rs.getInt("habitacion_id"),
                new ReservationChannelPolicy(
                        ReservationChannel.valueOf(rs.getString("canal")),
                        rs.getBoolean("reservable"),
                        rs.getString("motivo"))))
                .stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        ChannelPolicyRow::unitId,
                        LinkedHashMap::new,
                        java.util.stream.Collectors.mapping(
                                ChannelPolicyRow::policy,
                                java.util.stream.Collectors.toList())));
    }

    private Map<Integer, List<ReservationChannelPolicy>> loadApartmentPolicies() {
        return jdbcTemplate.query("""
                SELECT apartamento_id, canal, reservable, motivo
                FROM politica_canal_apartamento
                ORDER BY apartamento_id, canal
                """, (rs, rowNum) -> new ChannelPolicyRow(
                rs.getInt("apartamento_id"),
                new ReservationChannelPolicy(
                        ReservationChannel.valueOf(rs.getString("canal")),
                        rs.getBoolean("reservable"),
                        rs.getString("motivo"))))
                .stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        ChannelPolicyRow::unitId,
                        LinkedHashMap::new,
                        java.util.stream.Collectors.mapping(
                                ChannelPolicyRow::policy,
                                java.util.stream.Collectors.toList())));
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

    private record RoomConfigurationRow(int roomId, RoomConfiguration configuration) {
    }

    private record ChannelPolicyRow(int unitId, ReservationChannelPolicy policy) {
    }

    private record SeasonRow(CatalogSeason season, MonthDay start, MonthDay end) {
    }
}
