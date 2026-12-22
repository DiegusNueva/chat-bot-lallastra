package com.diegus.chatbotlallastra.domain.model;

public record AvailableUnit(String name) {
    public AvailableUnit {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Unit name must not be blank");
        }
        name = name.trim();
    }
}
