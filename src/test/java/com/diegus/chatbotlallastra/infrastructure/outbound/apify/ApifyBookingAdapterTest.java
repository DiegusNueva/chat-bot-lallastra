package com.diegus.chatbotlallastra.infrastructure.outbound.apify;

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

class ApifyBookingAdapterTest {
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
    void performsOnlyConfiguredReadOnlyActorLookupAndNormalizesAttribution() {
        stubFor(post(urlPathMatching("/v2/acts/booking-reader/run-sync-get-dataset-items"))
                .willReturn(okJson("""
                        [{"available":true,"units":[{"name":"Suite A"}],"confirmationRequired":true}]
                        """)));
        ApifyBookingAdapter adapter = adapter(true, "synthetic-token", "booking-reader", 500);

        var result = adapter.checkAvailability(query());

        assertThat(result.source()).isEqualTo(SourceType.BOOKING_APIFY);
        assertThat(result.available()).isTrue();
        assertThat(result.units()).extracting(unit -> unit.name()).containsExactly("Suite A");
        assertThat(wireMock.getAllServeEvents()).singleElement().satisfies(event -> {
            assertThat(event.getRequest().getUrl()).doesNotContain("synthetic-token");
            assertThat(event.getRequest().getHeader("Authorization")).isEqualTo("Bearer synthetic-token");
            assertThat(event.getRequest().getBodyAsString()).contains("checkIn", "checkOut", "adults");
        });
    }

    @Test
    void disabledOrUnconfiguredActorDoesNotMakeNetworkCalls() {
        ApifyBookingAdapter disabled = adapter(false, "synthetic-token", "booking-reader", 500);
        ApifyBookingAdapter missingToken = adapter(true, "", "booking-reader", 500);
        ApifyBookingAdapter missingActor = adapter(true, "synthetic-token", "", 500);

        assertThat(disabled.enabled()).isFalse();
        assertThat(missingToken.enabled()).isFalse();
        assertThat(missingActor.enabled()).isFalse();
        assertThatThrownBy(() -> disabled.checkAvailability(query()))
                .isInstanceOf(AvailabilitySourceException.class);
        assertThatThrownBy(() -> missingToken.checkAvailability(query()))
                .isInstanceOf(AvailabilitySourceException.class);
        assertThatThrownBy(() -> missingActor.checkAvailability(query()))
                .isInstanceOf(AvailabilitySourceException.class);
        assertThat(wireMock.getAllServeEvents()).isEmpty();
    }

    @Test
    void rejectsMalformedOutputAndCancelsTimedOutActorCall() {
        stubFor(post(anyUrl()).willReturn(okJson("{\"message\":\"not availability\"}")));
        ApifyBookingAdapter malformed = adapter(true, "synthetic-token", "booking-reader", 500);
        assertThatThrownBy(() -> malformed.checkAvailability(query()))
                .isInstanceOf(AvailabilitySourceException.class);

        wireMock.resetAll();
        stubFor(post(anyUrl()).willReturn(aResponse().withFixedDelay(250)
                .withBody("[{\"available\":true}]")));
        assertThatThrownBy(() -> adapter(true, "synthetic-token", "booking-reader", 50)
                .checkAvailability(query()))
                .isInstanceOf(AvailabilitySourceException.class)
                .hasFieldOrPropertyWithValue("kind", AvailabilitySourceException.Kind.TIMEOUT);
        assertThat(wireMock.getAllServeEvents()).hasSize(1);
    }

    private ApifyBookingAdapter adapter(boolean enabled, String token, String actorId, int timeoutMs) {
        return new ApifyBookingAdapter(HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(200)).build(), objectMapper,
                new AssistantProperties.Apify(token, actorId, wireMock.baseUrl(), enabled),
                new AssistantProperties.Timeouts(200, 15000, 3000, timeoutMs, 20000));
    }

    private AvailabilityQuery query() {
        return new AvailabilityQuery(LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                List.of(), AccommodationId.APARTAMENTOS);
    }
}
