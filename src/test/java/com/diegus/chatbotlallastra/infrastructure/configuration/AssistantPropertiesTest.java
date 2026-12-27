package com.diegus.chatbotlallastra.infrastructure.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class AssistantPropertiesTest {
    private static final String RETENTION_NOTICE = "Conservamos el estado mínimo necesario para mantener "
            + "el contexto de esta conversación durante 30 días desde tu última actividad. Después se elimina; "
            + "si vuelves a usar el mismo identificador de sesión, la conversación empieza sin el contexto anterior. "
            + "We keep only the minimum state needed for conversation context for 30 days after your last activity. "
            + "It is then deleted; if you reuse the same session ID, the conversation starts without its previous context.";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(AssistantPropertiesConfiguration.class)
            .withPropertyValues(
                    "PRIVACY_NOTICE_TEXT=" + RETENTION_NOTICE,
                    "PRIVACY_NOTICE_VERSION=v1",
                    "PRIVACY_NOTICE_URL=https://privacy.invalid/notice");

    @Test
    void bindsLocalDefaultsAndEnvironmentOverridesWithoutProviderCredentials() {
        contextRunner.run(context -> {
            assertThat(context.getStartupFailure()).isNull();
            AssistantProperties properties = context.getBean(AssistantProperties.class);
            assertThat(properties.ai().chatProvider()).isEqualTo("ollama");
            assertThat(properties.ai().embeddingProvider()).isEqualTo("ollama");
            assertThat(properties.pricing().vatRate()).isEqualByComparingTo("0.10");
            assertThat(context.getEnvironment().getProperty("spring.ai.ollama.chat.model"))
                    .isEqualTo("llama3.1");
            assertThat(context.getEnvironment().getProperty("spring.ai.ollama.embedding.model"))
                    .isEqualTo("nomic-embed-text");
        });

        contextRunner
                .withPropertyValues("spring.profiles.active=prod")
                .run(context -> {
                    assertThat(context.getStartupFailure()).isNull();
                    AssistantProperties properties = context.getBean(AssistantProperties.class);
                    assertThat(properties.ai().chatProvider()).isEqualTo("openai");
                    assertThat(properties.ai().embeddingProvider()).isEqualTo("openai");
                    assertThat(context.getEnvironment().getProperty("spring.ai.openai.chat.model"))
                            .isEqualTo("gpt-4o-mini");
                    assertThat(context.getEnvironment().getProperty("spring.ai.openai.embedding.model"))
                            .isEqualTo("text-embedding-3-small");
                    assertThat(context.getEnvironment().getProperty("spring.ai.openai.base-url"))
                            .isEqualTo("https://api.openai.com/v1");
                });

        contextRunner
                .withPropertyValues(
                        "spring.profiles.active=prod",
                        "AI_CHAT_PROVIDER=openai",
                        "AI_EMBEDDING_PROVIDER=ollama",
                        "OLLAMA_BASE_URL=https://ollama.invalid",
                        "OLLAMA_CHAT_MODEL=local-chat-test",
                        "OLLAMA_EMBEDDING_MODEL=local-embedding-test",
                        "OPENAI_BASE_URL=https://openai.invalid",
                        "OPENAI_CHAT_MODEL=cloud-chat-test",
                        "OPENAI_EMBEDDING_MODEL=cloud-embedding-test",
                        "OPENAI_API_KEY=synthetic-test-key",
                        "MISTERPLAN_MCP_URL=https://mister-plan.invalid/mcp",
                        "MISTERPLAN_MCP_TOKEN=synthetic-mcp-token",
                        "MISTERPLAN_MCP_ENABLED=true",
                        "BOOKING_MCP_URL=https://booking.invalid/mcp",
                        "BOOKING_API_KEY=synthetic-booking-key",
                        "BOOKING_AFFILIATE_ID=synthetic-affiliate",
                        "BOOKING_MCP_ENABLED=true",
                        "BOOKING_PROVIDER=BOTH",
                        "ASSISTANT_INTEGRATIONS_BOOKING_DEEP_LINK=https://booking.invalid/hotel",
                        "ASSISTANT_INTEGRATIONS_BOOKING_SEARCH_WIDGET_URL=https://booking.invalid/search",
                        "ASSISTANT_INTEGRATIONS_BOOKING_ALLOWED_HOSTS=booking.invalid",
                        "APIFY_API_TOKEN=synthetic-apify-token",
                        "APIFY_BOOKING_ACTOR_ID=synthetic-actor",
                        "APIFY_BOOKING_BASE_URL=https://apify.invalid",
                        "APIFY_ENABLED=true",
                        "HOTEL_WEBSITE_URL=https://hotel.invalid",
                        "APARTMENTS_WEBSITE_URL=https://apartments.invalid",
                        "HOTEL_SITEMAP_URL=https://hotel.invalid/sitemap",
                        "APARTMENTS_SITEMAP_URL=https://apartments.invalid/sitemap",
                        "CONNECT_TIMEOUT_MS=2100",
                        "LLM_TIMEOUT_MS=15100",
                        "RAG_TIMEOUT_MS=3100",
                        "MCP_TIMEOUT_MS=5100",
                        "CHAT_TIMEOUT_MS=20100")
                .run(context -> {
                    assertThat(context.getStartupFailure()).isNull();
                    AssistantProperties properties = context.getBean(AssistantProperties.class);
                    assertThat(properties.ai().chatProvider()).isEqualTo("openai");
                    assertThat(properties.ai().embeddingProvider()).isEqualTo("ollama");
                    assertThat(properties.integrations().misterPlan().url())
                            .isEqualTo("https://mister-plan.invalid/mcp");
                    assertThat(properties.integrations().misterPlan().token())
                            .isEqualTo("synthetic-mcp-token");
                    assertThat(properties.integrations().misterPlan().enabled()).isTrue();
                    assertThat(properties.integrations().booking().url())
                            .isEqualTo("https://booking.invalid/mcp");
                    assertThat(properties.integrations().booking().apiKey())
                            .isEqualTo("synthetic-booking-key");
                    assertThat(properties.integrations().booking().provider()).isEqualTo("BOTH");
                    assertThat(properties.integrations().booking().affiliateId())
                            .isEqualTo("synthetic-affiliate");
                    assertThat(properties.integrations().booking().enabled()).isTrue();
                    assertThat(properties.integrations().booking().deepLink())
                            .isEqualTo("https://booking.invalid/hotel");
                    assertThat(properties.integrations().booking().searchWidgetUrl())
                            .isEqualTo("https://booking.invalid/search");
                    assertThat(properties.integrations().booking().allowedHosts())
                            .isEqualTo("booking.invalid");
                    assertThat(properties.integrations().apify().apiToken())
                            .isEqualTo("synthetic-apify-token");
                    assertThat(properties.integrations().apify().actorId()).isEqualTo("synthetic-actor");
                    assertThat(properties.integrations().apify().baseUrl())
                            .isEqualTo("https://apify.invalid");
                    assertThat(properties.integrations().apify().enabled()).isTrue();
                    assertThat(properties.knowledge().hotelWebsiteUrl()).isEqualTo("https://hotel.invalid");
                    assertThat(properties.knowledge().apartmentsWebsiteUrl())
                            .isEqualTo("https://apartments.invalid");
                    assertThat(properties.knowledge().hotelSitemapUrl())
                            .isEqualTo("https://hotel.invalid/sitemap");
                    assertThat(properties.timeouts().connectMs()).isEqualTo(2100);
                    assertThat(properties.timeouts().llmMs()).isEqualTo(15100);
                    assertThat(properties.timeouts().ragMs()).isEqualTo(3100);
                    assertThat(properties.timeouts().mcpMs()).isEqualTo(5100);
                    assertThat(properties.timeouts().chatMs()).isEqualTo(20100);
                    assertThat(properties.privacyNotice().text()).isEqualTo(RETENTION_NOTICE);
                    assertThat(properties.privacyNotice().version()).isEqualTo("v1");
                    assertThat(properties.privacyNotice().url()).isEqualTo("https://privacy.invalid/notice");
                    assertThat(context.getEnvironment().getProperty("spring.ai.ollama.chat.model"))
                            .isEqualTo("local-chat-test");
                    assertThat(context.getEnvironment().getProperty("spring.ai.ollama.embedding.model"))
                            .isEqualTo("local-embedding-test");
                    assertThat(context.getEnvironment().getProperty("spring.ai.openai.chat.model"))
                            .isEqualTo("cloud-chat-test");
                    assertThat(context.getEnvironment().getProperty("spring.ai.openai.embedding.model"))
                            .isEqualTo("cloud-embedding-test");
                    assertThat(context.getEnvironment().getProperty("spring.ai.openai.base-url"))
                            .isEqualTo("https://openai.invalid");
                    assertThat(context.getEnvironment().getProperty("spring.ai.openai.api-key"))
                            .isEqualTo("synthetic-test-key");
                });
    }

    @Test
    void validatesRequiredBilingualNoticeAndAbsoluteHttpUrl() {
        contextRunner.run(context -> {
            assertThat(context.getStartupFailure()).isNull();
            assertThat(context.getBean(AssistantProperties.class).privacyNotice().text())
                    .contains("30 días desde tu última actividad", "30 days after your last activity");
        });

        contextRunner
                .withPropertyValues("PRIVACY_NOTICE_TEXT=", "PRIVACY_NOTICE_VERSION=", "PRIVACY_NOTICE_URL=")
                .run(context -> assertStartupFailureContains(context.getStartupFailure(),
                        "PRIVACY_NOTICE_TEXT, PRIVACY_NOTICE_VERSION, and PRIVACY_NOTICE_URL are required"));

        contextRunner
                .withPropertyValues("PRIVACY_NOTICE_TEXT=retention notice", "PRIVACY_NOTICE_VERSION=v1")
                .run(context -> assertStartupFailureContains(context.getStartupFailure(),
                        "must contain the Spanish and English FR-024 retention notice"));

        contextRunner
                .withPropertyValues("PRIVACY_NOTICE_URL=not-a-url")
                .run(context -> assertStartupFailureContains(context.getStartupFailure(),
                        "PRIVACY_NOTICE_URL must be an absolute HTTP or HTTPS URL"));
    }

    private void assertStartupFailureContains(Throwable failure, String expectedMessage) {
        assertThat(failure).isNotNull();
        while (failure.getCause() != null) {
            failure = failure.getCause();
        }
        assertThat(failure).hasMessageContaining(expectedMessage);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AssistantProperties.class)
    static class AssistantPropertiesConfiguration {
        @Bean
        PrivacyNoticeStartupValidator privacyNoticeStartupValidator(AssistantProperties properties) {
            return new PrivacyNoticeStartupValidator(properties);
        }
    }
}
