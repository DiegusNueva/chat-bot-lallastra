package com.diegus.chatbotlallastra.domain.model;

import java.util.List;
import java.util.Objects;

public record CatalogRoom(
        int id,
        String name,
        boolean listedAsAvailable,
        String type,
        boolean permitsExtraBed,
        List<SeasonalRoomRate> rates,
        List<RoomConfiguration> configurations,
        List<ReservationChannelPolicy> channelPolicies) {
    public CatalogRoom(
            int id,
            String name,
            boolean listedAsAvailable,
            String type,
            boolean permitsExtraBed,
            List<SeasonalRoomRate> rates) {
        this(id, name, listedAsAvailable, type, permitsExtraBed, rates, List.of(), List.of());
    }

    public CatalogRoom(
            int id,
            boolean listedAsAvailable,
            String type,
            boolean permitsExtraBed,
            List<SeasonalRoomRate> rates) {
        this(id, type, listedAsAvailable, type, permitsExtraBed, rates, List.of(), List.of());
    }

    public CatalogRoom {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("type must not be blank");
        }
        rates = List.copyOf(Objects.requireNonNull(rates, "rates must not be null"));
        configurations = List.copyOf(Objects.requireNonNull(
                configurations, "configurations must not be null"));
        channelPolicies = List.copyOf(Objects.requireNonNull(
                channelPolicies, "channelPolicies must not be null"));
    }
}
