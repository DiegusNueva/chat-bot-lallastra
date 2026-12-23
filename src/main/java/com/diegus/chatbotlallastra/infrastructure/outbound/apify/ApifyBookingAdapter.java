package com.diegus.chatbotlallastra.infrastructure.outbound.apify;

import com.diegus.chatbotlallastra.domain.model.AvailabilityQuery;
import com.diegus.chatbotlallastra.domain.model.AvailabilityResult;
import com.diegus.chatbotlallastra.domain.model.AvailabilitySourceException;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityPort;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import com.diegus.chatbotlallastra.infrastructure.outbound.mcp.AvailabilityPayloadMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class ApifyBookingAdapter implements AvailabilityPort {
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final AssistantProperties.Apify properties;
    private final Duration readTimeout;
    private final boolean enabled;

    public ApifyBookingAdapter(
            HttpClient httpClient,
            ObjectMapper objectMapper,
            AssistantProperties.Apify properties,
            AssistantProperties.Timeouts timeouts) {
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.readTimeout = Duration.ofMillis(timeouts.mcpMs());
        this.enabled = properties != null && properties.enabled()
                && hasText(properties.apiToken()) && hasText(properties.actorId())
                && validBaseUrl(properties.baseUrl()) && safeActorId(properties.actorId());
    }

    @Override
    public SourceType source() {
        return SourceType.BOOKING_APIFY;
    }

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public AvailabilityResult checkAvailability(AvailabilityQuery query) {
        if (!enabled || properties == null) {
            throw AvailabilitySourceException.disabled();
        }
        try {
            Map<String, Object> input = new LinkedHashMap<>();
            input.put("checkIn", query.checkIn().toString());
            input.put("checkOut", query.checkOut().toString());
            input.put("adults", query.adults());
            input.put("accommodationType", query.accommodationTypeValue());
            if (query.childrenAges() != null) {
                input.put("childrenAges", query.childrenAges());
            }
            String actorPath = "/v2/acts/" + URLEncoder.encode(properties.actorId(), StandardCharsets.UTF_8)
                    + "/run-sync-get-dataset-items";
            URI endpoint = URI.create(properties.baseUrl().replaceAll("/+$", "") + actorPath);
            HttpRequest request = HttpRequest.newBuilder(endpoint)
                    .timeout(readTimeout)
                    .header("Authorization", "Bearer " + properties.apiToken())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(input)))
                    .build();
            CompletableFuture<HttpResponse<String>> pending =
                    httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString());
            HttpResponse<String> response = await(pending);
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw AvailabilitySourceException.failure();
            }
            JsonNode payload = objectMapper.readTree(response.body());
            if (payload == null) {
                throw AvailabilitySourceException.failure();
            }
            if (payload.isArray()) {
                if (payload.isEmpty()) {
                    throw AvailabilitySourceException.failure();
                }
                payload = payload.get(0);
            }
            return AvailabilityPayloadMapper.normalize(payload, SourceType.BOOKING_APIFY);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw AvailabilitySourceException.timeout();
        } catch (TimeoutException exception) {
            throw AvailabilitySourceException.timeout();
        } catch (ExecutionException exception) {
            if (exception.getCause() instanceof HttpTimeoutException) {
                throw AvailabilitySourceException.timeout();
            }
            throw AvailabilitySourceException.failure();
        } catch (IOException | IllegalArgumentException exception) {
            throw AvailabilitySourceException.failure();
        }
    }

    private HttpResponse<String> await(CompletableFuture<HttpResponse<String>> pending)
            throws InterruptedException, ExecutionException, TimeoutException {
        try {
            return pending.get(readTimeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException exception) {
            pending.cancel(true);
            throw exception;
        } catch (InterruptedException exception) {
            pending.cancel(true);
            throw exception;
        }
    }

    private boolean validBaseUrl(String baseUrl) {
        if (!hasText(baseUrl)) {
            return false;
        }
        try {
            URI uri = URI.create(baseUrl);
            return uri.isAbsolute() && ("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme())) && uri.getHost() != null;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private boolean safeActorId(String actorId) {
        return hasText(actorId) && actorId.matches("[A-Za-z0-9_~.-]+");
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
