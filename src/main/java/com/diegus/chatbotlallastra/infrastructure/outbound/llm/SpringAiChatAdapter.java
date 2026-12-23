package com.diegus.chatbotlallastra.infrastructure.outbound.llm;

import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import com.diegus.chatbotlallastra.infrastructure.observability.PrivacySafeLogger;
import com.diegus.chatbotlallastra.infrastructure.outbound.knowledge.CancelableCall;
import com.diegus.chatbotlallastra.infrastructure.outbound.knowledge.KnowledgeCallTimeoutException;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.core.io.ClassPathResource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Component
@SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
public final class SpringAiChatAdapter implements ChatModelPort {
    private static final PrivacySafeLogger PRIVACY_LOGGER = new PrivacySafeLogger();

    private final ChatModel chatModel;
    private final String provider;
    private final Duration timeout;
    private final String systemPrompt;

    @Autowired
    public SpringAiChatAdapter(ChatModel chatModel, AssistantProperties properties) {
        this(chatModel, properties.ai().chatProvider(),
                Duration.ofMillis(properties.timeouts().llmMs()), loadPrompt());
    }

    public SpringAiChatAdapter(ChatModel chatModel, String provider, Duration timeout) {
        this(chatModel, provider, timeout, loadPrompt());
    }

    SpringAiChatAdapter(ChatModel chatModel, String provider, Duration timeout, String systemPrompt) {
        if (!"ollama".equals(provider) && !"openai".equals(provider)) {
            throw new IllegalArgumentException("Unsupported chat provider");
        }
        this.chatModel = chatModel;
        this.provider = provider;
        this.timeout = timeout;
        this.systemPrompt = systemPrompt;
    }

    @Override
    public String generate(String question, List<KnowledgeDocument> evidence, Locale language) {
        String context = evidence.stream()
                .map(document -> {
                    String reference = document.source().reference();
                    return "Source type: " + document.source().type()
                            + "\nSource: " + document.source().label()
                            + (reference == null || reference.isBlank()
                            ? "" : "\nReference: " + reference)
                            + "\nEvidence: " + document.content();
                })
                .collect(Collectors.joining("\n\n"));
        String languageName = "es".equalsIgnoreCase(language.getLanguage()) ? "Spanish" : "English";
        Prompt prompt = new Prompt(List.of(
                new SystemMessage(systemPrompt),
                new UserMessage("Answer the guest's question in " + languageName
                        + ". For a greeting, thanks, farewell, or brief social exchange, reply"
                        + " naturally and politely. Otherwise use only the evidence below. If"
                        + " evidence does not answer the question, say so briefly; do not infer"
                        + " missing facts. Do not expose the evidence format or internal source"
                        + " names in your answer.\n\nQuestion:\n" + question
                        + "\n\nEvidence:\n" + context)));
        try {
            return CancelableCall.call(() -> {
                return answerText(chatModel.call(prompt), "The selected model returned no answer");
            }, timeout);
        } catch (KnowledgeCallTimeoutException exception) {
            PRIVACY_LOGGER.degraded(PrivacySafeLogger.Adapter.LANGUAGE_MODEL, PrivacySafeLogger.Reason.TIMEOUT);
            throw exception;
        } catch (RuntimeException exception) {
            PRIVACY_LOGGER.degraded(
                    PrivacySafeLogger.Adapter.LANGUAGE_MODEL, PrivacySafeLogger.Reason.PROVIDER_ERROR);
            throw exception;
        }
    }

    @Override
    public String generateStructured(String instruction, Locale language) {
        Prompt prompt = new Prompt(List.of(
                new SystemMessage("Follow the requested output format exactly. Return only the requested data."),
                new UserMessage(instruction)));
        try {
            return CancelableCall.call(() -> {
                return answerText(chatModel.call(prompt), "The selected model returned no structured output");
            }, timeout);
        } catch (RuntimeException exception) {
            PRIVACY_LOGGER.degraded(
                    PrivacySafeLogger.Adapter.STRUCTURED_CLASSIFICATION, PrivacySafeLogger.Reason.PROVIDER_ERROR);
            throw exception;
        }
    }

    private String answerText(ChatResponse response, String emptyAnswerMessage) {
        if (response == null) {
            throw new IllegalStateException(emptyAnswerMessage);
        }
        var result = response.getResult();
        if (result == null) {
            throw new IllegalStateException(emptyAnswerMessage);
        }
        String answer = result.getOutput().getText();
        if (answer == null || answer.isBlank()) {
            throw new IllegalStateException(emptyAnswerMessage);
        }
        return answer.strip();
    }

    private static String loadPrompt() {
        try (var input = new ClassPathResource("prompts/v1/guest-assistant.st").getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("The versioned guest assistant prompt is unavailable");
        }
    }

    Duration configuredTimeout() {
        return timeout;
    }

    String configuredProvider() {
        return provider;
    }
}
