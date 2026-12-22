package com.diegus.chatbotlallastra.infrastructure.outbound.mcp;

import com.diegus.chatbotlallastra.domain.model.AvailabilityResult;
import com.diegus.chatbotlallastra.domain.model.AvailabilitySourceException;
import com.diegus.chatbotlallastra.domain.model.AvailableUnit;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class AvailabilityPayloadMapper {
    private AvailabilityPayloadMapper() {
    }

    public static AvailabilityResult normalize(JsonNode payload, SourceType source) {
        JsonNode data = unwrap(payload);
        if (data == null || !data.isObject()) {
            throw AvailabilitySourceException.failure();
        }

        Boolean available = explicitAvailability(data);
        if (available == null) {
            throw AvailabilitySourceException.failure();
        }

        List<AvailableUnit> units = new ArrayList<>();
        JsonNode unitList = data.path("units");
        if (unitList.isArray()) {
            for (JsonNode unit : unitList) {
                JsonNode name = unit.isTextual() ? unit : unit.path("name");
                if (name.isTextual() && !name.asText().isBlank()) {
                    units.add(new AvailableUnit(name.asText()));
                }
            }
        }
        JsonNode confirmation = data.path("confirmationRequired");
        boolean confirmationRequired = !confirmation.isBoolean() || confirmation.asBoolean();
        return new AvailabilityResult(source, available, units, Instant.now(), confirmationRequired);
    }

    public static JsonNode unwrap(JsonNode payload) {
        if (payload == null) {
            return null;
        }
        JsonNode structured = payload.path("structuredContent");
        if (structured.isObject()) {
            return structured;
        }
        JsonNode content = payload.path("content");
        if (content.isArray()) {
            for (JsonNode item : content) {
                JsonNode text = item.path("text");
                if (text.isTextual()) {
                    try {
                        JsonNode decoded = new com.fasterxml.jackson.databind.ObjectMapper()
                                .readTree(text.asText());
                        if (decoded.isObject()) {
                            return decoded;
                        }
                    } catch (Exception ignored) {
                        // Non-JSON tool text is not an availability confirmation.
                    }
                }
            }
        }
        return payload;
    }

    private static Boolean explicitAvailability(JsonNode data) {
        for (String field : List.of("available", "isAvailable")) {
            JsonNode value = data.path(field);
            if (value.isBoolean()) {
                return value.asBoolean();
            }
        }
        JsonNode status = data.path("status");
        if (status.isTextual()) {
            return switch (status.asText().trim().toLowerCase(java.util.Locale.ROOT)) {
                case "available" -> Boolean.TRUE;
                case "unavailable", "not_available" -> Boolean.FALSE;
                default -> null;
            };
        }
        return null;
    }
}
