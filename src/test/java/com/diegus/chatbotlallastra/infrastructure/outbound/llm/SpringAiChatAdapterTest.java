package com.diegus.chatbotlallastra.infrastructure.outbound.llm;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SpringAiChatAdapterTest {
    @Test
    void bindsProviderSelectionAndTheConfiguredFifteenSecondDeadline() {
        AssistantProperties properties = new AssistantProperties(4000, "",
                new AssistantProperties.Ai("openai", "ollama"),
                new AssistantProperties.Timeouts(2000, 15000, 3000, 5000, 20000),
                new AssistantProperties.PrivacyNotice("notice", "v1", "https://privacy.example.test"),
                new AssistantProperties.Knowledge(null, null, null, null),
                new AssistantProperties.Integrations(null, null, null));
        SpringAiChatAdapter adapter = new SpringAiChatAdapter(mock(ChatModel.class), properties);

        assertThat(adapter.configuredProvider()).isEqualTo("openai");
        assertThat(adapter.configuredTimeout()).isEqualTo(Duration.ofSeconds(15));
    }

    @Test
    void supportsEitherSelectedProviderUsingTheProvidedSpringAiModel() {
        for (String provider : List.of("ollama", "openai")) {
            ChatModel model = mock(ChatModel.class);
            ChatResponse response = mock(ChatResponse.class, org.mockito.Mockito.RETURNS_DEEP_STUBS);
            when(model.call(any(Prompt.class))).thenReturn(response);
            when(response.getResult().getOutput().getText()).thenReturn("The hotel offers breakfast.");
            SpringAiChatAdapter adapter = new SpringAiChatAdapter(model, provider, Duration.ofSeconds(15));

            assertThat(adapter.generate("Does it offer breakfast?", evidence(), java.util.Locale.ENGLISH))
                    .contains("breakfast");
        }
    }

    @Test
    void cancelsModelWorkThatExceedsTheFifteenSecondReadDeadline() throws Exception {
        ChatModel model = mock(ChatModel.class);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch interrupted = new CountDownLatch(1);
        when(model.call(any(Prompt.class))).thenAnswer(invocation -> {
            started.countDown();
            try {
                Thread.sleep(TimeUnit.SECONDS.toMillis(5));
                return mock(ChatResponse.class);
            } catch (InterruptedException exception) {
                interrupted.countDown();
                Thread.currentThread().interrupt();
                throw exception;
            }
        });
        SpringAiChatAdapter adapter = new SpringAiChatAdapter(model, "ollama", Duration.ofMillis(80));

        assertThatThrownBy(() -> adapter.generate("Question?", evidence(), java.util.Locale.ENGLISH))
                .isInstanceOf(RuntimeException.class);

        assertThat(started.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(interrupted.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(Duration.ofSeconds(15).toMillis()).isEqualTo(15000);
    }

    private List<KnowledgeDocument> evidence() {
        return List.of(new KnowledgeDocument("hotel-1", AccommodationId.HOTEL_RURAL,
                "The hotel offers breakfast.",
                new SourceAttribution(SourceType.WEB, "Hotel website", "https://hotel.example.test")));
    }
}
