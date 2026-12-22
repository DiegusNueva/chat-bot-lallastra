package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.GuestReply;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class AnswerMixedQuestionUseCase {
    private final AnswerKnowledgeQuestionUseCase knowledgeUseCase;
    private final CheckAvailabilityUseCase availabilityUseCase;
    private final LocalizedGuestReplyService replyService;

    public AnswerMixedQuestionUseCase(
            AnswerKnowledgeQuestionUseCase knowledgeUseCase,
            CheckAvailabilityUseCase availabilityUseCase,
            LocalizedGuestReplyService replyService) {
        this.knowledgeUseCase = Objects.requireNonNull(knowledgeUseCase);
        this.availabilityUseCase = Objects.requireNonNull(availabilityUseCase);
        this.replyService = Objects.requireNonNull(replyService);
    }

    public GuestReply answer(
            String question,
            AccommodationId accommodation,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges,
            Locale language) {
        GuestReply knowledge = knowledgeUseCase.answer(question, accommodation, language);
        GuestReply availability = availabilityUseCase.checkAvailability(
                checkIn, checkOut, adults, accommodation, childrenAges, language);
        return replyService.assemble(List.of(knowledge, availability), language);
    }
}
