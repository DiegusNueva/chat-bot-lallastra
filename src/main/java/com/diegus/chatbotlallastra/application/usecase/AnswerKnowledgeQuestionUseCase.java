package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class AnswerKnowledgeQuestionUseCase {
    private final KnowledgeSearchPort knowledgeSearch;
    private final ChatModelPort chatModel;
    private final ContactFallbackService fallbackService;

    public AnswerKnowledgeQuestionUseCase(
            KnowledgeSearchPort knowledgeSearch,
            ChatModelPort chatModel,
            ContactFallbackService fallbackService) {
        this.knowledgeSearch = Objects.requireNonNull(knowledgeSearch);
        this.chatModel = Objects.requireNonNull(chatModel);
        this.fallbackService = Objects.requireNonNull(fallbackService);
    }

    public GuestReply answer(String question, AccommodationId accommodation, Locale language) {
        Objects.requireNonNull(language, "language must not be null");
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("Question must not be blank");
        }
        if (accommodation == null) {
            return clarification(language);
        }
        try {
            List<KnowledgeDocument> evidence = knowledgeSearch.search(question, accommodation).stream()
                    .filter(document -> document.accommodation() == accommodation)
                    .filter(document -> document.source().type() == SourceType.WEB)
                    .toList();
            if (evidence.isEmpty()) {
                return fallback(language);
            }
            String answer = chatModel.generate(question, evidence, language);
            if (answer == null || answer.isBlank()) {
                return fallback(language);
            }
            List<SourceAttribution> sources = List.copyOf(new LinkedHashSet<>(
                    evidence.stream().map(KnowledgeDocument::source).toList()));
            return new GuestReply(answer, sources, true, false);
        } catch (RuntimeException exception) {
            return fallback(language);
        }
    }

    private GuestReply clarification(Locale language) {
        String answer = isSpanish(language)
                ? "¿Te refieres al Hotel Rural o a los Apartamentos La Llastra de Garaña?"
                : "Which accommodation do you mean: Hotel Rural or Apartamentos La Llastra de Garaña?";
        return new GuestReply(answer, List.of(), false, false);
    }

    private GuestReply fallback(Locale language) {
        String answer = fallbackService.createFallbackMessage(language);
        return new GuestReply(answer,
                List.of(new SourceAttribution(SourceType.FALLBACK, "Contact fallback", null)),
                false, true);
    }

    private boolean isSpanish(Locale language) {
        return "es".equalsIgnoreCase(language.getLanguage());
    }
}
