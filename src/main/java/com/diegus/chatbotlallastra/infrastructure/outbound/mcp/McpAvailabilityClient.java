package com.diegus.chatbotlallastra.infrastructure.outbound.mcp;

import com.diegus.chatbotlallastra.domain.model.AvailabilityQuery;
import com.diegus.chatbotlallastra.domain.model.AvailabilityResult;
import com.diegus.chatbotlallastra.domain.model.AvailabilitySourceException;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

final class McpAvailabilityClient {
    private static final String PROTOCOL_VERSION = "2025-03-26";
    private static final String SESSION_ID_HEADER = "Mcp-Session-Id";
    private static final String PROTOCOL_VERSION_HEADER = "MCP-Protocol-Version";
    private static final List<String> REQUIRED_FIELDS =
            List.of("checkIn", "checkOut", "adults", "accommodationType");
    private static final Set<String> SUPPORTED_FIELDS =
            Set.of("checkIn", "checkOut", "adults", "accommodationType", "childrenAges");
    private static final AtomicLong REQUEST_IDS = new AtomicLong();

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final URI endpoint;
    private final Map<String, String> headers;
    private final Duration readTimeout;
    private final SourceType source;

    McpAvailabilityClient(
            HttpClient httpClient,
            ObjectMapper objectMapper,
            String endpoint,
            Map<String, String> headers,
            Duration readTimeout,
            SourceType source) {
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
        this.endpoint = URI.create(endpoint);
        this.headers = Map.copyOf(headers);
        this.readTimeout = readTimeout;
        this.source = source;
    }

    AvailabilityResult check(AvailabilityQuery query) {
        McpReply initialized = initialize();
        JsonNode result = initialized.body().path("result");
        if (!PROTOCOL_VERSION.equals(result.path("protocolVersion").asText())) {
            throw AvailabilitySourceException.failure();
        }
        String sessionId = initialized.sessionId();
        notification("notifications/initialized", sessionId);

        List<JsonNode> discoveredTools = new ArrayList<>();
        JsonNode listing = request(REQUEST_IDS.incrementAndGet(), "tools/list", Map.of(), sessionId);
        addTools(listing, discoveredTools);
        String cursor = listing.path("result").path("nextCursor").asText(null);
        int pages = 1;
        while (cursor != null && !cursor.isBlank() && pages < 10) {
            listing = request(REQUEST_IDS.incrementAndGet(), "tools/list", Map.of("cursor", cursor), sessionId);
            addTools(listing, discoveredTools);
            cursor = listing.path("result").path("nextCursor").asText(null);
            pages++;
        }
        if (cursor != null && !cursor.isBlank()) {
            throw AvailabilitySourceException.incompatibleSchema();
        }
        List<ToolCapability> capabilities = compatibleCapabilities(discoveredTools);
        if (capabilities.size() != 1) {
            throw AvailabilitySourceException.incompatibleSchema();
        }
        ToolCapability capability = capabilities.getFirst();
        Map<String, Object> arguments = mapArguments(capability, query);
        JsonNode invoked = request(REQUEST_IDS.incrementAndGet(), "tools/call",
                Map.of("name", capability.name(), "arguments", arguments), sessionId);
        JsonNode toolResult = invoked.path("result");
        if (toolResult.path("isError").asBoolean(false)) {
            throw AvailabilitySourceException.failure();
        }
        return AvailabilityPayloadMapper.normalize(toolResult, source);
    }

    private McpReply initialize() {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("jsonrpc", "2.0");
        message.put("id", REQUEST_IDS.incrementAndGet());
        message.put("method", "initialize");
        message.put("params", Map.of(
                "protocolVersion", PROTOCOL_VERSION,
                "capabilities", Map.of(),
                "clientInfo", Map.of("name", "guest-assistant", "version", "1")));
        HttpResponse<String> response = post(message, null, false);
        JsonNode body = parseResponse(response.body());
        if (body.path("error").isObject()) {
            throw AvailabilitySourceException.failure();
        }
        return new McpReply(body, response.headers().firstValue(SESSION_ID_HEADER).orElse(null));
    }

    private void addTools(JsonNode listing, List<JsonNode> discoveredTools) {
        JsonNode tools = listing.path("result").path("tools");
        if (!tools.isArray()) {
            throw AvailabilitySourceException.incompatibleSchema();
        }
        tools.forEach(discoveredTools::add);
    }

    private List<ToolCapability> compatibleCapabilities(List<JsonNode> tools) {
        List<ToolCapability> matches = new ArrayList<>();
        for (JsonNode tool : tools) {
            JsonNode annotations = tool.path("annotations");
            if (!annotations.path("readOnlyHint").asBoolean(false)
                    || annotations.path("destructiveHint").asBoolean(false)) {
                continue;
            }
            String name = tool.path("name").asText("");
            String description = tool.path("description").asText("");
            String capabilityText = (name + " " + description).toLowerCase(java.util.Locale.ROOT);
            if (!capabilityText.contains("availab")
                    || containsMutationIntent(capabilityText)) {
                continue;
            }
            ToolCapability capability = parseCapability(name, tool.path("inputSchema"));
            if (capability != null) {
                matches.add(capability);
            }
        }
        return matches;
    }

    private boolean containsMutationIntent(String text) {
        String normalized = text.replaceAll("[^a-z0-9]+", " ");
        return normalized.matches("(?s).*\\b(create|update|delete|cancel|modify|reserve|book|pay)\\b.*");
    }

    private ToolCapability parseCapability(String name, JsonNode schema) {
        if (name.isBlank() || !"object".equals(schema.path("type").asText())) {
            return null;
        }
        JsonNode properties = schema.path("properties");
        if (!supports(properties, "checkIn", "string")
                || !supports(properties, "checkOut", "string")
                || !supports(properties, "adults", "integer")
                || !supports(properties, "accommodationType", "string")) {
            return null;
        }
        Set<String> required = new HashSet<>();
        JsonNode requiredNode = schema.path("required");
        if (requiredNode.isArray()) {
            requiredNode.forEach(value -> {
                if (value.isTextual()) {
                    required.add(value.asText());
                }
            });
        }
        if (!required.containsAll(REQUIRED_FIELDS)) {
            return null;
        }
        boolean childrenSupported = properties.has("childrenAges")
                && supportsChildrenAges(properties.path("childrenAges"));
        boolean childrenRequired = required.contains("childrenAges");
        if (childrenRequired && !childrenSupported) {
            return null;
        }
        if (required.stream().anyMatch(field ->
                !SUPPORTED_FIELDS.contains(field))) {
            return null;
        }
        return new ToolCapability(name, childrenSupported, childrenRequired);
    }

    private boolean supports(JsonNode properties, String name, String expectedType) {
        return properties.path(name).isObject()
                && expectedType.equals(properties.path(name).path("type").asText());
    }

    private boolean supportsChildrenAges(JsonNode schema) {
        return "array".equals(schema.path("type").asText())
                && "integer".equals(schema.path("items").path("type").asText());
    }

    private Map<String, Object> mapArguments(ToolCapability capability, AvailabilityQuery query) {
        Map<String, Object> arguments = new LinkedHashMap<>();
        arguments.put("checkIn", query.checkIn().toString());
        arguments.put("checkOut", query.checkOut().toString());
        arguments.put("adults", query.adults());
        arguments.put("accommodationType", query.accommodationTypeValue());
        if (capability.childrenRequired() && query.childrenAges() == null) {
            throw AvailabilitySourceException.missingChildrenAges();
        }
        if (capability.childrenRequired()) {
            arguments.put("childrenAges", query.childrenAges());
        }
        return arguments;
    }

    private JsonNode request(long id, String method, Map<String, ?> params) {
        return request(id, method, params, null);
    }

    private JsonNode request(long id, String method, Map<String, ?> params, String sessionId) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("jsonrpc", "2.0");
        message.put("id", id);
        message.put("method", method);
        message.put("params", params);
        HttpResponse<String> response = post(message, sessionId, true);
        JsonNode body = parseResponse(response.body());
        if (body.path("error").isObject()) {
            throw AvailabilitySourceException.failure();
        }
        return body;
    }

    private void notification(String method, String sessionId) {
        Map<String, Object> message = Map.of("jsonrpc", "2.0", "method", method);
        post(message, sessionId, true);
    }

    private HttpResponse<String> post(Map<String, ?> message, String sessionId, boolean initialized) {
        try {
            String body = objectMapper.writeValueAsString(message);
            HttpRequest.Builder request = HttpRequest.newBuilder(endpoint)
                    .timeout(readTimeout)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json, text/event-stream")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
            headers.forEach(request::header);
            if (sessionId != null && !sessionId.isBlank()) {
                //noinspection HttpHeaderInspection
                request.header(SESSION_ID_HEADER, sessionId);
            }
            if (initialized) {
                //noinspection HttpHeaderInspection
                request.header(PROTOCOL_VERSION_HEADER, PROTOCOL_VERSION);
            }
            CompletableFuture<HttpResponse<String>> pending =
                    httpClient.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString());
            try {
                HttpResponse<String> response = pending.get(readTimeout.toMillis(), TimeUnit.MILLISECONDS);
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    throw AvailabilitySourceException.failure();
                }
                return response;
            } catch (TimeoutException exception) {
                pending.cancel(true);
                throw AvailabilitySourceException.timeout();
            } catch (InterruptedException exception) {
                pending.cancel(true);
                Thread.currentThread().interrupt();
                throw AvailabilitySourceException.timeout();
            } catch (ExecutionException exception) {
                if (exception.getCause() instanceof HttpTimeoutException) {
                    throw AvailabilitySourceException.timeout();
                }
                throw AvailabilitySourceException.failure();
            }
        } catch (IOException exception) {
            throw AvailabilitySourceException.failure();
        }
    }

    private JsonNode parseResponse(String responseBody) {
        String json = responseBody;
        if (json != null && (json.startsWith("event:") || json.startsWith("data:"))) {
            json = json.lines()
                    .filter(line -> line.startsWith("data:"))
                    .map(line -> line.substring("data:".length()).trim())
                    .reduce((first, second) -> second)
                    .orElse("");
        }
        try {
            JsonNode response = objectMapper.readTree(json);
            if (response == null || !response.isObject()) {
                throw AvailabilitySourceException.failure();
            }
            return response;
        } catch (IOException exception) {
            throw AvailabilitySourceException.failure();
        }
    }

    private record ToolCapability(String name, boolean childrenSupported, boolean childrenRequired) {
    }

    private record McpReply(JsonNode body, String sessionId) {
    }
}
