package com.diegus.chatbotlallastra.infrastructure.configuration;

import com.diegus.chatbotlallastra.application.usecase.AnswerKnowledgeQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.AnswerMixedQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.AssistantSafetyPolicy;
import com.diegus.chatbotlallastra.application.usecase.ChatOrchestrationUseCase;
import com.diegus.chatbotlallastra.application.usecase.CheckAvailabilityUseCase;
import com.diegus.chatbotlallastra.application.usecase.ContactFallbackService;
import com.diegus.chatbotlallastra.application.usecase.ConversationContextService;
import com.diegus.chatbotlallastra.application.usecase.LocalizedGuestReplyService;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.domain.port.out.IntentClassificationPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import com.diegus.chatbotlallastra.domain.port.out.PropertyCatalogPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class GuestAssistantConfiguration {
    @Bean
    AnswerKnowledgeQuestionUseCase answerKnowledgeQuestionUseCase(
            KnowledgeSearchPort knowledgeSearchPort,
            ChatModelPort chatModelPort,
            ContactFallbackService contactFallbackService,
            PropertyCatalogPort propertyCatalogPort,
            AssistantProperties properties) {
        boolean catalogEnabled = !properties.integrations().booking().enabled()
                && !properties.integrations().misterPlan().enabled();
        return new AnswerKnowledgeQuestionUseCase(knowledgeSearchPort, chatModelPort, contactFallbackService,
                catalogEnabled ? propertyCatalogPort : null);
    }

    @Bean
    LocalizedGuestReplyService localizedGuestReplyService() {
        return new LocalizedGuestReplyService();
    }

    @Bean
    AnswerMixedQuestionUseCase answerMixedQuestionUseCase(
            AnswerKnowledgeQuestionUseCase answerKnowledgeQuestionUseCase,
            CheckAvailabilityUseCase checkAvailabilityUseCase,
            LocalizedGuestReplyService localizedGuestReplyService) {
        return new AnswerMixedQuestionUseCase(
                answerKnowledgeQuestionUseCase, checkAvailabilityUseCase, localizedGuestReplyService);
    }

    @Bean
    ChatOrchestrationUseCase chatOrchestrationUseCase(
            IntentClassificationPort intentClassificationPort,
            ConversationContextService conversationContextService,
            AnswerKnowledgeQuestionUseCase answerKnowledgeQuestionUseCase,
            CheckAvailabilityUseCase checkAvailabilityUseCase,
            AnswerMixedQuestionUseCase answerMixedQuestionUseCase) {
        return new ChatOrchestrationUseCase(
                intentClassificationPort, conversationContextService, answerKnowledgeQuestionUseCase,
                checkAvailabilityUseCase, answerMixedQuestionUseCase, new AssistantSafetyPolicy());
    }
}
