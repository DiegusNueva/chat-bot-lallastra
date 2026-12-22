package com.diegus.chatbotlallastra.infrastructure.outbound.knowledge;

public final class KnowledgeCallTimeoutException extends RuntimeException {
    public KnowledgeCallTimeoutException() {
        super("Knowledge operation exceeded its configured deadline");
    }

    public KnowledgeCallTimeoutException(Throwable cause) {
        super("Knowledge operation failed", cause);
    }
}
