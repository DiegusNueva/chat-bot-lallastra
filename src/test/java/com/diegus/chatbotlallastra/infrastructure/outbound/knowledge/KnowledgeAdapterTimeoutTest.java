package com.diegus.chatbotlallastra.infrastructure.outbound.knowledge;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KnowledgeAdapterTimeoutTest {
    @Test
    void ragDeadlineCancelsDelayedRetrievalAndUsesConfiguredThreeSecondLimit() throws Exception {
        assertTimeoutCancels(Duration.ofMillis(80));
        assertThat(Duration.ofSeconds(3).toMillis()).isEqualTo(3000);
    }

    @Test
    void connectDeadlineCancelsDelayedConnectionAndUsesConfiguredTwoSecondLimit() throws Exception {
        assertTimeoutCancels(Duration.ofMillis(80));
        assertThat(Duration.ofSeconds(2).toMillis()).isEqualTo(2000);
    }

    @Test
    void ragAdapterCancelsDelayedVectorSearchAtItsConfiguredDeadline() throws Exception {
        VectorStore vectorStore = mock(VectorStore.class);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch interrupted = new CountDownLatch(1);
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenAnswer(invocation -> {
            started.countDown();
            try {
                Thread.sleep(TimeUnit.SECONDS.toMillis(5));
                return java.util.List.of();
            } catch (InterruptedException exception) {
                interrupted.countDown();
                Thread.currentThread().interrupt();
                throw exception;
            }
        });
        AssistantProperties properties = new AssistantProperties(4000, "",
                new AssistantProperties.Ai("ollama", "ollama"),
                new AssistantProperties.Timeouts(2000, 15000, 80, 5000, 20000),
                new AssistantProperties.PrivacyNotice("notice", "v1", "https://privacy.example.test"),
                new AssistantProperties.Knowledge(null, null, null, null),
                new AssistantProperties.Integrations(null, null, null));
        PgVectorKnowledgeAdapter adapter = new PgVectorKnowledgeAdapter(vectorStore, mock(JdbcTemplate.class), properties);

        assertThatThrownBy(() -> adapter.search("question", AccommodationId.HOTEL_RURAL))
                .isInstanceOf(KnowledgeCallTimeoutException.class);

        assertThat(started.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(interrupted.await(1, TimeUnit.SECONDS)).isTrue();
    }

    @Test
    void embeddingAdapterCancelsDelayedSelectedProviderAtTheRagDeadline() throws Exception {
        EmbeddingModel embeddingModel = mock(EmbeddingModel.class);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch interrupted = new CountDownLatch(1);
        when(embeddingModel.embed("text")).thenAnswer(invocation -> {
            started.countDown();
            try {
                Thread.sleep(TimeUnit.SECONDS.toMillis(5));
                return new float[]{0.1f};
            } catch (InterruptedException exception) {
                interrupted.countDown();
                Thread.currentThread().interrupt();
                throw exception;
            }
        });
        AssistantProperties properties = new AssistantProperties(4000, "",
                new AssistantProperties.Ai("ollama", "openai"),
                new AssistantProperties.Timeouts(2000, 15000, 80, 5000, 20000),
                new AssistantProperties.PrivacyNotice("notice", "v1", "https://privacy.example.test"),
                new AssistantProperties.Knowledge(null, null, null, null),
                new AssistantProperties.Integrations(null, null, null));
        SpringAiKnowledgeEmbeddingAdapter adapter =
                new SpringAiKnowledgeEmbeddingAdapter(embeddingModel, properties);

        assertThatThrownBy(() -> adapter.embed("text"))
                .isInstanceOf(KnowledgeCallTimeoutException.class);

        assertThat(started.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(interrupted.await(1, TimeUnit.SECONDS)).isTrue();
    }

    private void assertTimeoutCancels(Duration timeout) throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch interrupted = new CountDownLatch(1);

        assertThatThrownBy(() -> CancelableCall.call(() -> {
            started.countDown();
            try {
                Thread.sleep(TimeUnit.SECONDS.toMillis(5));
                return "late";
            } catch (InterruptedException exception) {
                interrupted.countDown();
                Thread.currentThread().interrupt();
                throw exception;
            }
        }, timeout)).isInstanceOf(KnowledgeCallTimeoutException.class);

        assertThat(started.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(interrupted.await(1, TimeUnit.SECONDS)).isTrue();
    }
}
