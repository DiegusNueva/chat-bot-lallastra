package com.diegus.chatbotlallastra.infrastructure.configuration;

import org.springframework.context.annotation.Configuration;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.http.client.JdkClientHttpRequestFactory;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Set;

@Configuration
public class AiProviderConfiguration {

    private static final Set<String> SUPPORTED_PROVIDERS = Set.of("ollama", "openai");

    public AiProviderConfiguration(AssistantProperties properties) {
        requireSupportedProvider(properties.ai().chatProvider(), "AI_CHAT_PROVIDER");
        requireSupportedProvider(properties.ai().embeddingProvider(), "AI_EMBEDDING_PROVIDER");
    }

    @org.springframework.context.annotation.Bean
    RestClientCustomizer aiProviderTimeouts(AssistantProperties properties) {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.timeouts().connectMs()))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(client);
        requestFactory.setReadTimeout(Duration.ofMillis(properties.timeouts().llmMs()));
        return builder -> builder.requestFactory(requestFactory);
    }

    private void requireSupportedProvider(String provider, String settingName) {
        if (!SUPPORTED_PROVIDERS.contains(provider)) {
            throw new IllegalStateException(settingName + " must be either 'ollama' or 'openai'");
        }
    }
}
