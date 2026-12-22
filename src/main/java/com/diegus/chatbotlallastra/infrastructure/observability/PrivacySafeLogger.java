package com.diegus.chatbotlallastra.infrastructure.observability;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PrivacySafeLogger {
    private static final Logger LOGGER = LoggerFactory.getLogger(PrivacySafeLogger.class);

    public enum Adapter {
        LANGUAGE_MODEL("language-model"),
        STRUCTURED_CLASSIFICATION("structured-classification"),
        INTENT_CLASSIFICATION("intent-classification"),
        KNOWLEDGE_RETRIEVAL("knowledge-retrieval"),
        KNOWLEDGE_EMBEDDING("knowledge-embedding");

        private final String logValue;

        Adapter(String logValue) {
            this.logValue = logValue;
        }
    }

    public enum Reason {
        TIMEOUT("timeout"),
        PROVIDER_ERROR("provider-error");

        private final String logValue;

        Reason(String logValue) {
            this.logValue = logValue;
        }
    }

    public void degraded(Adapter adapter, Reason reason) {
        LOGGER.atWarn()
                .addKeyValue("adapter", adapter.logValue)
                .addKeyValue("reason", reason.logValue)
                .log("Assistant response degraded");
    }
}
