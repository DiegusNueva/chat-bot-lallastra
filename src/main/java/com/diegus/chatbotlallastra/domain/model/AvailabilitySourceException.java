package com.diegus.chatbotlallastra.domain.model;

public final class AvailabilitySourceException extends RuntimeException {
    private final Kind kind;

    private AvailabilitySourceException(Kind kind) {
        super("Availability source did not return a usable result");
        this.kind = kind;
    }

    public static AvailabilitySourceException timeout() {
        return new AvailabilitySourceException(Kind.TIMEOUT);
    }

    public static AvailabilitySourceException failure() {
        return new AvailabilitySourceException(Kind.SOURCE_FAILURE);
    }

    public static AvailabilitySourceException disabled() {
        return new AvailabilitySourceException(Kind.DISABLED);
    }

    public static AvailabilitySourceException incompatibleSchema() {
        return new AvailabilitySourceException(Kind.SCHEMA_MISMATCH);
    }

    public static AvailabilitySourceException missingChildrenAges() {
        return new AvailabilitySourceException(Kind.MISSING_CHILDREN_AGES);
    }

    public Kind kind() {
        return kind;
    }

    public enum Kind {
        TIMEOUT,
        SOURCE_FAILURE,
        DISABLED,
        SCHEMA_MISMATCH,
        MISSING_CHILDREN_AGES
    }
}
