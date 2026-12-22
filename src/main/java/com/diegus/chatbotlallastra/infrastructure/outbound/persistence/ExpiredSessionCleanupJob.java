package com.diegus.chatbotlallastra.infrastructure.outbound.persistence;

import com.diegus.chatbotlallastra.domain.port.out.ConversationHistoryPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class ExpiredSessionCleanupJob {

    private static final Logger LOGGER = LoggerFactory.getLogger(ExpiredSessionCleanupJob.class);

    private final ConversationHistoryPort conversationHistoryPort;

    public ExpiredSessionCleanupJob(ConversationHistoryPort conversationHistoryPort) {
        this.conversationHistoryPort = Objects.requireNonNull(conversationHistoryPort);
    }

    @Scheduled(cron = "0 0 2 * * *")
    public void cleanExpiredSessions() {
        int deletedSessions = conversationHistoryPort.deleteExpiredSessions();
        LOGGER.info("Expired session cleanup completed; deletedSessions={}", deletedSessions);
    }
}
