package com.diegus.chatbotlallastra.infrastructure.outbound.knowledge;

import com.diegus.chatbotlallastra.domain.port.out.KnowledgeIngestionPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public final class KnowledgeRefreshJob {
    private static final Logger LOGGER = LoggerFactory.getLogger(KnowledgeRefreshJob.class);
    private final KnowledgeIngestionPort ingestionPort;

    public KnowledgeRefreshJob(KnowledgeIngestionPort ingestionPort) {
        this.ingestionPort = ingestionPort;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void ingestInitially() {
        attemptIngestion("initial");
    }

    @Scheduled(initialDelay = 86_400_000, fixedRate = 86_400_000)
    public void refreshDaily() {
        attemptIngestion("daily-refresh");
    }

    private void attemptIngestion(String attempt) {
        try {
            ingestionPort.ingestConfiguredContent();
        } catch (RuntimeException exception) {
            LOGGER.warn("Knowledge ingestion attempt failed; attempt={}", attempt);
        }
    }
}
