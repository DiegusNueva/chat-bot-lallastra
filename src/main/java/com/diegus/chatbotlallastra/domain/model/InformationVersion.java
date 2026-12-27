package com.diegus.chatbotlallastra.domain.model;

import java.time.Instant;
import java.util.Objects;

public record InformationVersion(
        long id,
        String version,
        Status status,
        Instant publishedAt) {

    public InformationVersion {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive");
        }
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("version must not be blank");
        }
        Objects.requireNonNull(status, "status must not be null");
        if (status == Status.PUBLISHED && publishedAt == null) {
            throw new IllegalArgumentException("publishedAt is required for published versions");
        }
    }

    public enum Status {
        DRAFT,
        PUBLISHED,
        RETIRED
    }
}
