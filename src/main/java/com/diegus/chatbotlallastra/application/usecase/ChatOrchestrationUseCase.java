package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.ConversationSession;
import com.diegus.chatbotlallastra.domain.model.GuestIntent;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.port.out.IntentClassificationPort;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public final class ChatOrchestrationUseCase {
    private final IntentClassificationPort intentClassification;
    private final ConversationContextService contextService;
    private final AnswerKnowledgeQuestionUseCase knowledgeUseCase;
    private final CheckAvailabilityUseCase availabilityUseCase;
    private final AnswerMixedQuestionUseCase mixedQuestionUseCase;
    private final AssistantSafetyPolicy safetyPolicy;

    public ChatOrchestrationUseCase(
            IntentClassificationPort intentClassification,
            ConversationContextService contextService,
            AnswerKnowledgeQuestionUseCase knowledgeUseCase,
            CheckAvailabilityUseCase availabilityUseCase,
            AnswerMixedQuestionUseCase mixedQuestionUseCase) {
        this(intentClassification, contextService, knowledgeUseCase, availabilityUseCase,
                mixedQuestionUseCase, new AssistantSafetyPolicy());
    }

    public ChatOrchestrationUseCase(
            IntentClassificationPort intentClassification,
            ConversationContextService contextService,
            AnswerKnowledgeQuestionUseCase knowledgeUseCase,
            CheckAvailabilityUseCase availabilityUseCase,
            AnswerMixedQuestionUseCase mixedQuestionUseCase,
            AssistantSafetyPolicy safetyPolicy) {
        this.intentClassification = Objects.requireNonNull(intentClassification);
        this.contextService = Objects.requireNonNull(contextService);
        this.knowledgeUseCase = Objects.requireNonNull(knowledgeUseCase);
        this.availabilityUseCase = Objects.requireNonNull(availabilityUseCase);
        this.mixedQuestionUseCase = Objects.requireNonNull(mixedQuestionUseCase);
        this.safetyPolicy = Objects.requireNonNull(safetyPolicy);
    }

    public GuestReply answer(
            UUID sessionId,
            String message,
            AccommodationId accommodation,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges,
            Locale language) {
        Objects.requireNonNull(message, "message must not be null");
        Objects.requireNonNull(language, "language must not be null");
        var refusal = safetyPolicy.evaluate(message, language);
        if (refusal.isPresent()) {
            return refusal.orElseThrow();
        }
        GuestIntent intent = intentClassification.classify(message, language);
        if (intent == null) {
            intent = new GuestIntent(GuestIntent.Type.UNCLEAR, null, null, null, null, List.of());
        }
        ConversationSession context = contextService.updateContext(
                sessionId, intent, accommodation, checkIn, checkOut, adults, childrenAges, language);

        return switch (intent.type()) {
            case INFORMATION -> knowledgeUseCase.answer(message, context.accommodation(), language);
            case AVAILABILITY -> availabilityUseCase.checkAvailability(
                    context.arrivalDate(), context.departureDate(), context.adults(),
                    context.accommodation(), context.childrenAges(), language);
            case MIXED -> mixedQuestionUseCase.answer(message, context.accommodation(),
                    context.arrivalDate(), context.departureDate(), context.adults(),
                    context.childrenAges(), language);
            case CONVERSATIONAL -> knowledgeUseCase.answerConversational(message, language);
            case UNCLEAR -> clarification(language);
            case OUT_OF_SCOPE -> outOfScope(language);
        };
    }

    private GuestReply clarification(Locale language) {
        String answer = isSpanish(language)
                ? "¿Puedes darme más detalles sobre lo que necesitas?"
                : "Could you provide a little more detail about what you need?";
        return new GuestReply(answer, List.of(), false, false);
    }

    private GuestReply outOfScope(Locale language) {
        String answer = isSpanish(language)
                ? "Puedo ayudarte con información y disponibilidad del alojamiento."
                : "I can help with accommodation information and availability.";
        return new GuestReply(answer, List.of(), false, false);
    }

    private boolean isSpanish(Locale language) {
        return "es".equalsIgnoreCase(language.getLanguage());
    }
}
