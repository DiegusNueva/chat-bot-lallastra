package com.diegus.chatbotlallastra.infrastructure.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "contact")
public record ContactProperties(String phone, String whatsappNumber, String email) {
}
