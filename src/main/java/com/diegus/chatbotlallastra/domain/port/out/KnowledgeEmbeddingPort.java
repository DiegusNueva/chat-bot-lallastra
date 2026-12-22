package com.diegus.chatbotlallastra.domain.port.out;

public interface KnowledgeEmbeddingPort {
    float[] embed(String text);
}
