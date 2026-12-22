package com.diegus.chatbotlallastra.infrastructure.configuration;

import com.diegus.chatbotlallastra.application.usecase.CheckAvailabilityUseCase;
import com.diegus.chatbotlallastra.application.usecase.ContactFallbackService;
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityDiscrepancyPort;
import com.diegus.chatbotlallastra.infrastructure.outbound.apify.ApifyBookingAdapter;
import com.diegus.chatbotlallastra.infrastructure.outbound.mcp.AvailabilityDiscrepancyLogger;
import com.diegus.chatbotlallastra.infrastructure.outbound.mcp.MisterPlanAvailabilityAdapter;
import com.diegus.chatbotlallastra.infrastructure.outbound.mcp.OfficialBookingAvailabilityAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;

@Configuration(proxyBeanMethods = false)
public class McpClientConfiguration {
    @Bean
    ObjectMapper availabilityObjectMapper() {
        return new ObjectMapper();
    }

    @Bean
    HttpClient availabilityHttpClient(AssistantProperties properties) {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.timeouts().connectMs()))
                .build();
    }

    @Bean
    MisterPlanAvailabilityAdapter misterPlanAvailabilityAdapter(
            HttpClient availabilityHttpClient,
            ObjectMapper objectMapper,
            AssistantProperties properties) {
        return new MisterPlanAvailabilityAdapter(availabilityHttpClient, objectMapper,
                properties.integrations().misterPlan(), properties.timeouts());
    }

    @Bean
    OfficialBookingAvailabilityAdapter officialBookingAvailabilityAdapter(
            HttpClient availabilityHttpClient,
            ObjectMapper objectMapper,
            AssistantProperties properties) {
        return new OfficialBookingAvailabilityAdapter(availabilityHttpClient, objectMapper,
                properties.integrations().booking(), properties.timeouts());
    }

    @Bean
    ApifyBookingAdapter apifyBookingAdapter(
            HttpClient availabilityHttpClient,
            ObjectMapper objectMapper,
            AssistantProperties properties) {
        return new ApifyBookingAdapter(availabilityHttpClient, objectMapper,
                properties.integrations().apify(), properties.timeouts());
    }

    @Bean
    AvailabilityDiscrepancyPort availabilityDiscrepancyPort() {
        return new AvailabilityDiscrepancyLogger();
    }

    @Bean
    CheckAvailabilityUseCase checkAvailabilityUseCase(
            MisterPlanAvailabilityAdapter misterPlan,
            OfficialBookingAvailabilityAdapter officialBooking,
            ApifyBookingAdapter apify,
            AssistantProperties properties,
            ContactFallbackService fallbackService,
            AvailabilityDiscrepancyPort discrepancyPort) {
        return new CheckAvailabilityUseCase(misterPlan, List.of(officialBooking, apify),
                properties.integrations().booking().provider(), fallbackService,
                discrepancyPort, Duration.ofMillis(properties.timeouts().chatMs()));
    }
}
