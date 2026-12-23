package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import com.diegus.chatbotlallastra.domain.port.out.PropertyCatalogPort;

import java.math.RoundingMode;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.text.Normalizer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class AnswerKnowledgeQuestionUseCase {
    private final KnowledgeSearchPort knowledgeSearch;
    private final ChatModelPort chatModel;
    private final ContactFallbackService fallbackService;
    private final PropertyCatalogPort propertyCatalog;

    public AnswerKnowledgeQuestionUseCase(
            KnowledgeSearchPort knowledgeSearch,
            ChatModelPort chatModel,
            ContactFallbackService fallbackService) {
        this(knowledgeSearch, chatModel, fallbackService, null);
    }

    public AnswerKnowledgeQuestionUseCase(
            KnowledgeSearchPort knowledgeSearch,
            ChatModelPort chatModel,
            ContactFallbackService fallbackService,
            PropertyCatalogPort propertyCatalog) {
        this.knowledgeSearch = Objects.requireNonNull(knowledgeSearch);
        this.chatModel = Objects.requireNonNull(chatModel);
        this.fallbackService = Objects.requireNonNull(fallbackService);
        this.propertyCatalog = propertyCatalog;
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
            GuestReply catalogReply = catalogReplyIfApplicable(question, accommodation, language);
            if (catalogReply != null) {
                return catalogReply;
            }

            List<KnowledgeDocument> evidence = knowledgeSearch.search(question, accommodation).stream()
                    .filter(document -> document.accommodation() == accommodation)
                    .filter(document -> document.source().type() == SourceType.WEB)
                    .toList();
            if (evidence.isEmpty()) {
                return Objects.requireNonNullElseGet(
                        catalogReply(accommodation, language),
                        () -> fallback(language));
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

    private GuestReply catalogReplyIfApplicable(
            String question,
            AccommodationId accommodation,
            Locale language) {
        return isCatalogQuestion(question) ? catalogReply(accommodation, language) : null;
    }

    private boolean isCatalogQuestion(String question) {
        String normalized = Normalizer.normalize(question, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        return Stream.of(
                "precio", "precios", "tarifa", "tarifas", "coste", "cuanto cuesta",
                "price", "prices", "rate", "rates", "cost",
                "habitacion", "habitaciones", "room", "rooms",
                "apartamento", "apartamentos", "apartment", "apartments",
                "temporada", "temporadas", "season", "seasons",
                "capacidad", "capacity", "cama supletoria", "extra bed")
                .anyMatch(normalized::contains);
    }

    private GuestReply catalogReply(AccommodationId accommodation, Locale language) {
        if (propertyCatalog == null) {
            return null;
        }
        var catalogAccommodation = propertyCatalog.findAccommodation(accommodation);
        var rooms = propertyCatalog.findRooms(accommodation);
        var apartments = propertyCatalog.findApartments(accommodation);
        if (catalogAccommodation.isEmpty() || (rooms.isEmpty() && apartments.isEmpty())) {
            return null;
        }
        StringBuilder answer = new StringBuilder(catalogAccommodation.orElseThrow().description());
        if (!rooms.isEmpty()) {
            answer.append(isSpanish(language) ? " Habitaciones: " : " Rooms: ");
            answer.append(rooms.stream()
                    .map(room -> room.type() + " [" + room.rates().stream()
                            .map(rate -> rate.season() + ": " + formatMoney(rate.basePrice())
                                    + (isSpanish(language)
                                    ? " EUR; suplemento cama supletoria: "
                                    : " EUR; extra-bed supplement: ")
                                    + formatMoney(rate.extraBedSupplement()) + " EUR")
                            .collect(Collectors.joining(", ")) + "]")
                    .collect(Collectors.joining("; ")));
        }
        if (!apartments.isEmpty()) {
            answer.append(isSpanish(language) ? " Apartamentos: " : " Apartments: ");
            answer.append(apartments.stream()
                    .map(apartment -> (isSpanish(language) ? "capacidad " : "capacity ")
                            + apartment.capacity() + ": " + apartment.rates().stream()
                            .map(rate -> rate.season() + ": " + formatMoney(rate.nightlyPrice())
                                    + " EUR/noche")
                            .collect(Collectors.joining(", "))
                            + (isSpanish(language)
                            ? "; suplemento para cuatro personas: "
                            : "; four-person supplement: ")
                            + formatMoney(apartment.fourGuestSupplement()) + " EUR")
                    .collect(Collectors.joining("; ")));
        }
        answer.append(isSpanish(language)
                ? " Los precios se muestran por temporada. No hay una regla configurada para convertir"
                        + " fechas como julio a una temporada ni para calcular un total del periodo."
                        + " Los suplementos se muestran por separado."
                : " Prices are listed by season. No rule is configured to map dates such as July"
                        + " to a season or calculate a period total. Supplements are shown separately.");
        return new GuestReply(answer.toString(), List.of(
                new SourceAttribution(SourceType.PROPERTY_CATALOG, "property-catalog", null)), true, false);
    }

    private String formatMoney(java.math.BigDecimal amount) {
        return amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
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
