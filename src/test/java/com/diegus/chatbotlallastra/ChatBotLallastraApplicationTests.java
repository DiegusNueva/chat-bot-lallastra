package com.diegus.chatbotlallastra;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;

@SpringBootTest(properties = {
        "spring.ai.model.chat=none",
        "spring.ai.model.embedding=none",
        "spring.ai.model.audio.speech=none",
        "spring.ai.model.audio.transcription=none",
        "spring.ai.model.decision=none",
        "spring.ai.model.moderation=none",
        "spring.ai.model.image=none",
        "assistant.privacy-notice.text=30 d\u00edas desde tu \u00faltima actividad. Retention is kept for 30 days after your last activity.",
        "assistant.privacy-notice.version=test",
        "assistant.privacy-notice.url=https://privacy.example.test/notice",
        "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,org.springframework.ai.vectorstore.pgvector.autoconfigure.PgVectorStoreAutoConfiguration"
})
class ChatBotLallastraApplicationTests {

    @Test
    void contextLoads() {
    }

    @TestConfiguration
    static class TestDependencies {

        @Bean
        JdbcTemplate jdbcTemplate() {
            return org.mockito.Mockito.mock(JdbcTemplate.class);
        }

        @Bean
        ChatModel chatModel() {
            return org.mockito.Mockito.mock(ChatModel.class);
        }

        @Bean
        EmbeddingModel embeddingModel() {
            return org.mockito.Mockito.mock(EmbeddingModel.class);
        }

        @Bean
        VectorStore vectorStore() {
            return org.mockito.Mockito.mock(VectorStore.class);
        }
    }
}
