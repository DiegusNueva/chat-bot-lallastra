package com.diegus.chatbotlallastra.domain.model;

import java.util.List;
import java.util.Objects;

public record GuestInformationCatalog(
        InformationVersion version,
        List<AccommodationFact> facts,
        List<NearbyRecommendation> recommendations) {

    public GuestInformationCatalog {
        Objects.requireNonNull(version, "version must not be null");
        facts = List.copyOf(Objects.requireNonNull(facts, "facts must not be null"));
        recommendations = List.copyOf(
                Objects.requireNonNull(recommendations, "recommendations must not be null"));
    }
}
