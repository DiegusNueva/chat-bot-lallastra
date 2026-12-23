package com.diegus.chatbotlallastra.domain.model;

import java.util.Objects;

public record KnowledgeDocument(
        String id,
        AccommodationId accommodation,
        String content,
        SourceAttribution source) {

    public KnowledgeDocument {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Knowledge document id must not be blank");
        }
        Objects.requireNonNull(accommodation, "accommodation must not be null");
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Knowledge document content must not be blank");
        }
        Objects.requireNonNull(source, "source must not be null");
        if (source.type() != SourceType.WEB && source.type() != SourceType.PROPERTY_CATALOG) {
            throw new IllegalArgumentException("Knowledge documents must have a web or property-catalog source");
        }
    }
}
