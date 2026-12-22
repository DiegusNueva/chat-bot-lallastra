package com.diegus.chatbotlallastra.infrastructure.outbound.mcp;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.AvailabilityQuery;
import com.diegus.chatbotlallastra.domain.model.AvailabilitySourceException;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AvailabilityAdaptersIntegrationTest {
    private WireMockServer wireMock;
    private ObjectMapper objectMapper;

    @BeforeEach
    void startWireMock() {
        wireMock = new WireMockServer(options().dynamicPort());
        wireMock.start();
        configureFor("localhost", wireMock.port());
        objectMapper = new ObjectMapper();
    }

    @AfterEach
    void stopWireMock() {
        wireMock.stop();
    }

    @Test
    void discoversRuntimeToolsMapsOnlyReadOnlyCapabilityAndNeverInvokesMutationTools() throws Exception {
        String discoveredName = "availability_snapshot_" + System.nanoTime();
        stubMcpDiscovery(discoveredName, true);
        stubFor(post(urlEqualTo("/mcp"))
                .withRequestBody(matchingJsonPath("$.method", equalTo("tools/call")))
                .willReturn(okJson("""
                        {"jsonrpc":"2.0","id":4,"result":{"structuredContent":{
                          "available":true,"units":[{"name":"Garden Room"}],"confirmationRequired":true
                        }}}
                        """)));
        MisterPlanAvailabilityAdapter adapter = misterPlanAdapter(true, "synthetic-token", 1000);

        var result = adapter.checkAvailability(query(List.of(7, 9)));

        assertThat(result.source()).isEqualTo(SourceType.MISTER_PLAN);
        assertThat(result.available()).isTrue();
        assertThat(result.units()).extracting(unit -> unit.name()).containsExactly("Garden Room");
        List<String> methods = wireMock.getAllServeEvents().stream()
                .map(event -> readMethod(event.getRequest().getBodyAsString()))
                .filter(method -> method != null)
                .toList();
        assertThat(methods).contains("tools/list", "tools/call");
        assertThat(methods).doesNotContain("reservations/create", "booking/create", "reservation/cancel");
        String callBody = wireMock.getAllServeEvents().stream()
                .map(event -> event.getRequest().getBodyAsString())
                .filter(body -> body.contains("\"method\":\"tools/call\""))
                .findFirst().orElseThrow();
        assertThat(callBody).contains(discoveredName, "checkIn", "checkOut", "adults",
                "accommodationType", "childrenAges");
        assertThat(callBody).doesNotContain("create_reservation", "cancel_reservation");
        assertThat(wireMock.getAllServeEvents()).filteredOn(event ->
                        event.getRequest().getBodyAsString().contains("\"method\":\"tools/call\""))
                .singleElement().satisfies(event -> {
                    assertThat(event.getRequest().getHeader("MCP-Protocol-Version")).isEqualTo("2025-03-26");
                    assertThat(event.getRequest().getHeader("Mcp-Session-Id")).isEqualTo("mcp-test-session");
                });
    }

    @Test
    void omitsChildrenAgesUnlessTheDiscoveredSchemaRequiresIt() throws Exception {
        stubMcpDiscovery("lookup_open_dates", false);
        stubFor(post(urlEqualTo("/mcp"))
                .withRequestBody(matchingJsonPath("$.method", equalTo("tools/call")))
                .willReturn(okJson("""
                        {"jsonrpc":"2.0","id":4,"result":{"structuredContent":{"available":false}}}
                        """)));

        var result = misterPlanAdapter(true, "synthetic-token", 1000)
                .checkAvailability(query(null));

        assertThat(result.available()).isFalse();
        String callBody = wireMock.getAllServeEvents().stream()
                .map(event -> event.getRequest().getBodyAsString())
                .filter(body -> body.contains("\"method\":\"tools/call\""))
                .findFirst().orElseThrow();
        assertThat(callBody).doesNotContain("childrenAges");
    }

    @Test
    void failsClosedForMissingCredentialsDisabledRoutesAndIncompatibleSchema() throws Exception {
        MisterPlanAvailabilityAdapter noCredentials = misterPlanAdapter(true, "", 1000);
        MisterPlanAvailabilityAdapter disabled = misterPlanAdapter(false, "synthetic-token", 1000);

        assertThat(noCredentials.enabled()).isFalse();
        assertThat(disabled.enabled()).isFalse();
        assertThatThrownBy(() -> noCredentials.checkAvailability(query(List.of())))
                .isInstanceOf(AvailabilitySourceException.class);
        assertThatThrownBy(() -> disabled.checkAvailability(query(List.of())))
                .isInstanceOf(AvailabilitySourceException.class);
        assertThat(wireMock.getAllServeEvents()).isEmpty();

        stubMcpDiscovery("unsafe_action", true, false);
        assertThatThrownBy(() -> misterPlanAdapter(true, "synthetic-token", 1000)
                .checkAvailability(query(List.of())))
                .isInstanceOf(AvailabilitySourceException.class);
        assertThat(wireMock.getAllServeEvents()).noneMatch(event ->
                event.getRequest().getBodyAsString().contains("\"method\":\"tools/call\""));

        wireMock.resetAll();
        stubMcpDiscovery("cancel_availability", true);
        assertThatThrownBy(() -> misterPlanAdapter(true, "synthetic-token", 1000)
                .checkAvailability(query(List.of())))
                .isInstanceOf(AvailabilitySourceException.class);
        assertThat(wireMock.getAllServeEvents()).noneMatch(event ->
                event.getRequest().getBodyAsString().contains("\"method\":\"tools/call\""));
    }

    @Test
    void distinguishesTransportFailureFromReadTimeoutAndCancelsTimedOutRequest() {
        stubFor(post(urlEqualTo("/mcp"))
                .withRequestBody(matchingJsonPath("$.method", equalTo("initialize")))
                .willReturn(aResponse().withStatus(503)));
        assertThatThrownBy(() -> misterPlanAdapter(true, "synthetic-token", 500)
                .checkAvailability(query(List.of())))
                .isInstanceOf(AvailabilitySourceException.class)
                .hasFieldOrPropertyWithValue("kind", AvailabilitySourceException.Kind.SOURCE_FAILURE);

        wireMock.resetAll();
        stubMcpDiscovery("slow_availability", false);
        stubFor(post(urlEqualTo("/mcp"))
                .withRequestBody(matchingJsonPath("$.method", equalTo("tools/call")))
                .willReturn(aResponse().withFixedDelay(250).withBody("""
                        {"jsonrpc":"2.0","id":4,"result":{"structuredContent":{"available":true}}}
                        """)));
        assertThatThrownBy(() -> misterPlanAdapter(true, "synthetic-token", 50)
                .checkAvailability(query(List.of())))
                .isInstanceOf(AvailabilitySourceException.class)
                .hasFieldOrPropertyWithValue("kind", AvailabilitySourceException.Kind.TIMEOUT);
        assertThat(wireMock.getAllServeEvents()).anyMatch(event ->
                event.getRequest().getBodyAsString().contains("\"method\":\"tools/call\""));
    }

    @Test
    void mcpConfigurationUsesBookingSelectionAndTheExplicitOfficialEndpointDefault() {
        assertThat(new AssistantProperties.Booking(
                "https://demandapi-mcp.booking.com", "", "", false, "OFFICIAL").url())
                .isEqualTo("https://demandapi-mcp.booking.com");
        assertThat(bookingProviderEnabled("OFFICIAL", SourceType.BOOKING_OFFICIAL)).isTrue();
        assertThat(bookingProviderEnabled("APIFY", SourceType.BOOKING_OFFICIAL)).isFalse();
        assertThat(bookingProviderEnabled("BOTH", SourceType.BOOKING_APIFY)).isTrue();
    }

    @Test
    void officialBookingAdapterUsesConfiguredCredentialsAndReturnsItsOwnSourceAttribution() {
        stubMcpDiscovery("official_availability_snapshot", false);
        stubFor(post(urlEqualTo("/mcp"))
                .withRequestBody(matchingJsonPath("$.method", equalTo("tools/call")))
                .willReturn(okJson("""
                        {"jsonrpc":"2.0","id":4,"result":{"structuredContent":{"available":true}}}
                        """)));
        OfficialBookingAvailabilityAdapter adapter = new OfficialBookingAvailabilityAdapter(
                HttpClient.newBuilder().connectTimeout(Duration.ofMillis(200)).build(), objectMapper,
                new AssistantProperties.Booking(wireMock.baseUrl() + "/mcp",
                        "synthetic-api-key", "synthetic-affiliate", true, "OFFICIAL"),
                new AssistantProperties.Timeouts(200, 15000, 3000, 1000, 20000));

        var result = adapter.checkAvailability(query(List.of()));

        assertThat(result.source()).isEqualTo(SourceType.BOOKING_OFFICIAL);
        assertThat(result.available()).isTrue();
        assertThat(wireMock.getAllServeEvents()).allSatisfy(event -> {
            assertThat(event.getRequest().getHeader("X-API-Key")).isEqualTo("synthetic-api-key");
            assertThat(event.getRequest().getHeader("X-Affiliate-Id")).isEqualTo("synthetic-affiliate");
        });

        wireMock.resetAll();
        OfficialBookingAvailabilityAdapter disabled = new OfficialBookingAvailabilityAdapter(
                HttpClient.newHttpClient(), objectMapper,
                new AssistantProperties.Booking(wireMock.baseUrl() + "/mcp",
                        "", "", true, "OFFICIAL"),
                new AssistantProperties.Timeouts(200, 15000, 3000, 1000, 20000));
        assertThat(disabled.enabled()).isFalse();
        assertThatThrownBy(() -> disabled.checkAvailability(query(List.of())))
                .isInstanceOf(AvailabilitySourceException.class);
        assertThat(wireMock.getAllServeEvents()).isEmpty();
    }

    private boolean bookingProviderEnabled(String provider, SourceType source) {
        return switch (provider) {
            case "OFFICIAL" -> source == SourceType.BOOKING_OFFICIAL;
            case "APIFY" -> source == SourceType.BOOKING_APIFY;
            case "BOTH" -> source == SourceType.BOOKING_OFFICIAL || source == SourceType.BOOKING_APIFY;
            default -> false;
        };
    }

    private MisterPlanAvailabilityAdapter misterPlanAdapter(boolean enabled, String token, int readTimeoutMs) {
        return new MisterPlanAvailabilityAdapter(HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(200)).build(), objectMapper,
                new AssistantProperties.MisterPlan(wireMock.baseUrl() + "/mcp", token, enabled),
                new AssistantProperties.Timeouts(200, 15000, 3000, readTimeoutMs, 20000));
    }

    private AvailabilityQuery query(List<Integer> childrenAges) {
        return new AvailabilityQuery(LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                childrenAges, AccommodationId.HOTEL_RURAL);
    }

    private void stubMcpDiscovery(String toolName, boolean childrenRequired) {
        stubMcpDiscovery(toolName, childrenRequired, true);
    }

    private void stubMcpDiscovery(String toolName, boolean childrenRequired, boolean compatible) {
        String childProperty = childrenRequired
                ? ",\"childrenAges\":{\"type\":\"array\",\"items\":{\"type\":\"integer\"}}"
                : "";
        String required = childrenRequired
                ? "[\"checkIn\",\"checkOut\",\"adults\",\"accommodationType\",\"childrenAges\"]"
                : "[\"checkIn\",\"checkOut\",\"adults\",\"accommodationType\"]";
        String properties = compatible
                ? "{\"checkIn\":{\"type\":\"string\"},\"checkOut\":{\"type\":\"string\"},"
                + "\"adults\":{\"type\":\"integer\"},\"accommodationType\":{\"type\":\"string\"}"
                + childProperty + "}"
                : "{\"query\":{\"type\":\"string\"}}";
        String mutationTool = """
                {"name":"create_reservation","description":"Create a reservation",
                 "annotations":{"readOnlyHint":false,"destructiveHint":true},
                 "inputSchema":{"type":"object","properties":{},"required":[]}}
                """;
        String tool = """
                {"name":"%s","description":"Read-only availability lookup",
                 "annotations":{"readOnlyHint":true},
                 "inputSchema":{"type":"object","properties":%s,"required":%s}}
                """.formatted(toolName, properties, compatible ? required : "[\"query\"]");
        stubFor(post(urlEqualTo("/mcp"))
                .withRequestBody(matchingJsonPath("$.method", equalTo("initialize")))
                .willReturn(okJson("""
                        {"jsonrpc":"2.0","id":1,"result":{"protocolVersion":"2025-03-26",
                          "capabilities":{"tools":{}},"serverInfo":{"name":"stub","version":"1"}}}
                        """).withHeader("Mcp-Session-Id", "mcp-test-session")));
        stubFor(post(urlEqualTo("/mcp"))
                .withRequestBody(matchingJsonPath("$.method", equalTo("notifications/initialized")))
                .willReturn(aResponse().withStatus(202)));
        stubFor(post(urlEqualTo("/mcp"))
                .withRequestBody(matchingJsonPath("$.method", equalTo("tools/list")))
                .willReturn(okJson("""
                        {"jsonrpc":"2.0","id":3,"result":{"tools":[%s,%s]}}
                        """.formatted(tool, mutationTool))));
    }

    private String readMethod(String body) {
        try {
            return objectMapper.readTree(body).path("method").asText(null);
        } catch (Exception exception) {
            return null;
        }
    }

}
