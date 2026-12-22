package com.diegus.chatbotlallastra.infrastructure.configuration;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

@Configuration
public class CorsConfiguration implements WebMvcConfigurer {

    private final List<String> allowedOrigins;

    public CorsConfiguration(AssistantProperties properties) {
        this.allowedOrigins = Arrays.stream(Objects.requireNonNull(properties.corsAllowedOrigins()).split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .peek(this::validateOrigin)
                .toList();
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (!allowedOrigins.isEmpty()) {
            registry.addMapping("/api/v1/**")
                    .allowedOrigins(allowedOrigins.toArray(String[]::new))
                    .allowedMethods("POST", "OPTIONS")
                    .allowedHeaders("Content-Type", "Accept");
        }
    }

    private void validateOrigin(String origin) {
        URI uri;
        try {
            uri = URI.create(origin);
        } catch (IllegalArgumentException exception) {
            throw invalidOrigin();
        }
        if (origin.contains("*")
                || !uri.isAbsolute()
                || uri.getHost() == null
                || uri.getUserInfo() != null
                || uri.getQuery() != null
                || uri.getFragment() != null
                || (uri.getPath() != null && !uri.getPath().isEmpty())
                || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) {
            throw invalidOrigin();
        }
    }

    private IllegalStateException invalidOrigin() {
        return new IllegalStateException("CORS_ALLOWED_ORIGINS must contain explicit HTTP or HTTPS origins only");
    }
}
