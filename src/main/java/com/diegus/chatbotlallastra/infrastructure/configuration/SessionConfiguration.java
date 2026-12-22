package com.diegus.chatbotlallastra.infrastructure.configuration;

import com.diegus.chatbotlallastra.application.usecase.ConversationContextService;
import com.diegus.chatbotlallastra.domain.model.SessionRetentionPolicy;
import com.diegus.chatbotlallastra.domain.port.out.ConversationHistoryPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class SessionConfiguration {

    @Bean
    Clock systemClock() {
        return Clock.systemUTC();
    }

    @Bean
    SessionRetentionPolicy sessionRetentionPolicy() {
        return SessionRetentionPolicy.fixed();
    }

    @Bean
    ConversationContextService conversationContextService(
            ConversationHistoryPort conversationHistoryPort,
            SessionRetentionPolicy sessionRetentionPolicy,
            Clock clock) {
        return new ConversationContextService(conversationHistoryPort, sessionRetentionPolicy, clock);
    }
}
