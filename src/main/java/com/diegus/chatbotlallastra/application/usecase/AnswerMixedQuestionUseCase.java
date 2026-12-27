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
        return answer(question, accommodation, checkIn, checkOut, adults, childrenAges, null, language);
    }

    public GuestReply answer(
            String question,
            AccommodationId accommodation,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges,
            Boolean extraBed,
            Locale language) {
        GuestReply knowledge = isPriceQuestion(question)
                && hasPricingContext(checkIn, checkOut, adults, childrenAges)
                ? knowledgeUseCase.answer(
                question, accommodation, checkIn, checkOut, adults, childrenAges, extraBed, language)
                : knowledgeUseCase.answer(question, accommodation, language);
        GuestReply availability = availabilityUseCase.checkAvailability(
                checkIn, checkOut, adults, accommodation, childrenAges, language);
        return replyService.assemble(List.of(knowledge, availability), language);
    }

    private boolean hasPricingContext(
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges) {
        return checkIn != null || checkOut != null || adults != null
                || (childrenAges != null && !childrenAges.isEmpty());
    }

    private boolean isPriceQuestion(String question) {
        String normalized = question == null ? "" : question.toLowerCase(Locale.ROOT);
        return normalized.contains("precio")
                || normalized.contains("tarifa")
                || normalized.contains("coste")
                || normalized.contains("cuánto")
                || normalized.contains("cuanto")
                || normalized.contains("price")
                || normalized.contains("rate")
                || normalized.contains("cost")
                || normalized.contains("iva")
                || normalized.contains("vat")
                || normalized.contains("cama supletoria")
                || normalized.contains("extra bed")
                || normalized.contains("estancia")
                || normalized.contains("stay");
    }
}
