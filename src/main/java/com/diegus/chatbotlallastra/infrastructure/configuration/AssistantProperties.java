package com.diegus.chatbotlallastra.infrastructure.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "assistant")
public record AssistantProperties(
        int maxMessageLength,
        String corsAllowedOrigins,
        Ai ai,
        Timeouts timeouts,
        PrivacyNotice privacyNotice,
        Knowledge knowledge,
        Integrations integrations) {

    public record Ai(String chatProvider, String embeddingProvider) {
    }

    public record Timeouts(int connectMs, int llmMs, int ragMs, int mcpMs, int chatMs) {
    }

    public record PrivacyNotice(String text, String version, String url) {
    }

    public record Knowledge(
            String hotelWebsiteUrl,
            String apartmentsWebsiteUrl,
            String hotelSitemapUrl,
            String apartmentsSitemapUrl) {
    }

    public record Integrations(MisterPlan misterPlan, Booking booking, Apify apify) {
    }

    public record MisterPlan(String url, String token, boolean enabled) {
    }

    public record Booking(
            String url,
            String apiKey,
            String affiliateId,
            boolean enabled,
            String provider,
            String deepLink,
            String searchWidgetUrl,
            String allowedHosts) {
        @ConstructorBinding
        public Booking {
        }

        public Booking(String url, String apiKey, String affiliateId, boolean enabled, String provider) {
            this(url, apiKey, affiliateId, enabled, provider, "", "", "");
        }
    }

    public record Apify(String apiToken, String actorId, String baseUrl, boolean enabled) {
    }
}
