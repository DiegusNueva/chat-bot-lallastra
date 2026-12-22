package com.diegus.chatbotlallastra.domain.model;

import java.util.Objects;

public record ContactOption(ContactChannel channel, String value) {
    public ContactOption {
        Objects.requireNonNull(channel, "channel must not be null");
        value = Objects.requireNonNull(value, "value must not be null").trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("value must not be blank");
        }
    }
}
