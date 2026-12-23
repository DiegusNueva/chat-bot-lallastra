package com.diegus.chatbotlallastra.infrastructure.outbound.knowledge;

import com.diegus.chatbotlallastra.domain.port.out.KnowledgeEmbeddingPort;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import com.diegus.chatbotlallastra.infrastructure.observability.PrivacySafeLogger;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
public final class SpringAiKnowledgeEmbeddingAdapter implements KnowledgeEmbeddingPort {
    private static final PrivacySafeLogger PRIVACY_LOGGER = new PrivacySafeLogger();

    private final EmbeddingModel embeddingModel;
    private final Duration ragTimeout;

    public SpringAiKnowledgeEmbeddingAdapter(EmbeddingModel embeddingModel, AssistantProperties properties) {
        this.embeddingModel = embeddingModel;
        this.ragTimeout = Duration.ofMillis(properties.timeouts().ragMs());
    }

    @Override
    public float[] embed(String text) {
        try {
            return CancelableCall.call(() -> embeddingModel.embed(text), ragTimeout);
        } catch (KnowledgeCallTimeoutException exception) {
            PRIVACY_LOGGER.degraded(
                    PrivacySafeLogger.Adapter.KNOWLEDGE_EMBEDDING, PrivacySafeLogger.Reason.TIMEOUT);
            throw exception;
        } catch (RuntimeException exception) {
            PRIVACY_LOGGER.degraded(
                    PrivacySafeLogger.Adapter.KNOWLEDGE_EMBEDDING, PrivacySafeLogger.Reason.PROVIDER_ERROR);
            throw exception;
        }
    }
}
