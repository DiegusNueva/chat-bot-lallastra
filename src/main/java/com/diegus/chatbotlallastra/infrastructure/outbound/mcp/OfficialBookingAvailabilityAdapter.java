package com.diegus.chatbotlallastra.infrastructure.outbound.mcp;

import com.diegus.chatbotlallastra.domain.model.AvailabilityQuery;
import com.diegus.chatbotlallastra.domain.model.AvailabilityResult;
import com.diegus.chatbotlallastra.domain.model.AvailabilitySourceException;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityPort;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

public final class OfficialBookingAvailabilityAdapter implements AvailabilityPort {
    private final McpAvailabilityClient client;
    private final boolean enabled;

    public OfficialBookingAvailabilityAdapter(
            HttpClient httpClient,
            ObjectMapper objectMapper,
            AssistantProperties.Booking properties,
            AssistantProperties.Timeouts timeouts) {
        this.enabled = properties != null && properties.enabled()
                && validEndpoint(properties.url()) && hasText(properties.apiKey()) && hasText(properties.affiliateId());
        this.client = enabled
                ? new McpAvailabilityClient(httpClient, objectMapper, properties.url(),
                Map.of("X-API-Key", properties.apiKey(), "X-Affiliate-Id", properties.affiliateId()),
                Duration.ofMillis(timeouts.mcpMs()), SourceType.BOOKING_OFFICIAL)
                : null;
    }

    @Override
    public SourceType source() {
        return SourceType.BOOKING_OFFICIAL;
    }

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public AvailabilityResult checkAvailability(AvailabilityQuery query) {
        if (!enabled) {
            throw AvailabilitySourceException.disabled();
        }
        return client.check(query);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private boolean validEndpoint(String value) {
        if (!hasText(value)) {
            return false;
        }
        try {
            java.net.URI uri = java.net.URI.create(value);
            return uri.isAbsolute() && uri.getHost() != null
                    && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
