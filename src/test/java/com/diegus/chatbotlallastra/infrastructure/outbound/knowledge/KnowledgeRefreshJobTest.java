package com.diegus.chatbotlallastra.infrastructure.outbound.knowledge;

import com.diegus.chatbotlallastra.domain.port.out.KnowledgeIngestionPort;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class KnowledgeRefreshJobTest {
    @Test
    void attemptsInitialIngestionAndRefreshesAtLeastDailyWithoutNetworkInTheUnitTest() throws Exception {
        KnowledgeIngestionPort ingestionPort = mock(KnowledgeIngestionPort.class);
        KnowledgeRefreshJob job = new KnowledgeRefreshJob(ingestionPort);

        job.ingestInitially();
        job.refreshDaily();

        verify(ingestionPort, org.mockito.Mockito.times(2)).ingestConfiguredContent();
        assertThat(KnowledgeRefreshJob.class.getMethod("ingestInitially")
                .getAnnotation(EventListener.class).value()).containsExactly(ApplicationReadyEvent.class);
        Scheduled schedule = KnowledgeRefreshJob.class.getMethod("refreshDaily").getAnnotation(Scheduled.class);
        assertThat(schedule.initialDelay()).isEqualTo(86_400_000);
        assertThat(schedule.fixedRate()).isEqualTo(86_400_000);
    }

    @Test
    void failedIngestionAttemptDoesNotDisableFutureAttempts() {
        KnowledgeIngestionPort ingestionPort = mock(KnowledgeIngestionPort.class);
        org.mockito.Mockito.doThrow(new IllegalStateException("synthetic"))
                .doNothing().when(ingestionPort).ingestConfiguredContent();
        KnowledgeRefreshJob job = new KnowledgeRefreshJob(ingestionPort);

        job.ingestInitially();
        job.refreshDaily();

        verify(ingestionPort, org.mockito.Mockito.times(2)).ingestConfiguredContent();
    }
}
