package com.diegus.chatbotlallastra.infrastructure.configuration;

import com.diegus.chatbotlallastra.application.usecase.ContactFallbackService;
import com.diegus.chatbotlallastra.domain.port.out.ContactOptionsPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ContactFallbackConfiguration {
    @Bean
    ContactFallbackService contactFallbackService(ContactOptionsPort contactOptionsPort) {
        return new ContactFallbackService(contactOptionsPort);
    }
}
