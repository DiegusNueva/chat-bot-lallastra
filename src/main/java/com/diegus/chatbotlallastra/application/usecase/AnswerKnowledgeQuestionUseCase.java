package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.CatalogAccommodation;
import com.diegus.chatbotlallastra.domain.model.CatalogApartment;
import com.diegus.chatbotlallastra.domain.model.CatalogRoom;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.model.SeasonalApartmentRate;
import com.diegus.chatbotlallastra.domain.model.SeasonalRoomRate;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import com.diegus.chatbotlallastra.domain.port.out.PropertyCatalogPort;

import java.math.RoundingMode;
import java.util.ArrayList;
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
            List<KnowledgeDocument> evidence = new ArrayList<>();
            boolean catalogQuestion = isCatalogQuestion(question);
            if (catalogQuestion) {
                evidence.addAll(catalogEvidence(accommodation, language));
            }
            if (!catalogQuestion || evidence.isEmpty()) {
                evidence.addAll(knowledgeSearch.search(question, accommodation).stream()
                        .filter(document -> document.accommodation() == accommodation)
                        .filter(document -> document.source().type() == SourceType.WEB)
                        .toList());
            }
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

    public GuestReply answerConversational(String message, Locale language) {
        Objects.requireNonNull(language, "language must not be null");
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Message must not be blank");
        }
        try {
            String answer = chatModel.generate(message, List.of(), language);
            if (answer == null || answer.isBlank()) {
                return fallback(language);
            }
            return new GuestReply(answer, List.of(), false, false);
        } catch (RuntimeException exception) {
            return fallback(language);
        }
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

    private List<KnowledgeDocument> catalogEvidence(AccommodationId accommodation, Locale language) {
        if (propertyCatalog == null) {
            return List.of();
        }
        var catalogAccommodation = propertyCatalog.findAccommodation(accommodation);
        var rooms = propertyCatalog.findRooms(accommodation);
        var apartments = propertyCatalog.findApartments(accommodation);
        if (catalogAccommodation.isEmpty() || (rooms.isEmpty() && apartments.isEmpty())) {
            return List.of();
        }

        String content = formatCatalogEvidence(catalogAccommodation.orElseThrow(), rooms, apartments, language);
        return List.of(new KnowledgeDocument(
                "property-catalog-" + accommodation.name().toLowerCase(Locale.ROOT),
                accommodation,
                content,
                new SourceAttribution(
                        SourceType.PROPERTY_CATALOG,
                        isSpanish(language) ? "Catálogo de alojamientos" : "Accommodation catalog",
                        null)));
    }

    private String formatCatalogEvidence(
            CatalogAccommodation accommodation,
            List<CatalogRoom> rooms,
            List<CatalogApartment> apartments,
            Locale language) {
        StringBuilder evidence = new StringBuilder()
                .append("Accommodation: ").append(accommodation.name())
                .append("\nDescription: ").append(accommodation.description());
        if (!rooms.isEmpty()) {
            evidence.append("\nRooms:");
            rooms.stream()
                    .map(this::formatRoomEvidence)
                    .distinct()
                    .forEach(line -> evidence.append("\n- ").append(line));
        }
        if (!apartments.isEmpty()) {
            evidence.append("\nApartments:");
            apartments.stream()
                    .map(this::formatApartmentEvidence)
                    .distinct()
                    .forEach(line -> evidence.append("\n- ").append(line));
        }
        evidence.append(isSpanish(language)
                ? "\nCatalog rules: prices are listed by season; no rule is configured to map"
                        + " calendar dates to a season or calculate a period total; supplements"
                        + " must be shown separately."
                : "\nCatalog rules: prices are listed by season; no rule is configured to map"
                        + " calendar dates to a season or calculate a period total; supplements"
                        + " must be shown separately.");
        return evidence.toString();
    }

    private String formatRoomEvidence(CatalogRoom room) {
        return new StringBuilder("Name: ").append(room.name())
                .append("; type: ").append(room.type())
                .append("; extra bed permitted: ").append(room.permitsExtraBed())
                .append("; rates: ")
                .append(room.rates().stream()
                        .map(this::formatRoomRate)
                        .collect(Collectors.joining(", ")))
                .toString();
    }

    private String formatRoomRate(SeasonalRoomRate rate) {
        return rate.season() + " base price " + formatMoney(rate.basePrice())
                + " EUR; extra-bed supplement " + formatMoney(rate.extraBedSupplement()) + " EUR";
    }

    private String formatApartmentEvidence(CatalogApartment apartment) {
        return new StringBuilder("Name: ").append(apartment.name())
                .append("; capacity: ").append(apartment.capacity())
                .append("; extra bed permitted: ").append(apartment.permitsExtraBed())
                .append("; rates: ")
                .append(apartment.rates().stream()
                        .map(this::formatApartmentRate)
                        .collect(Collectors.joining(", ")))
                .append("; four-person supplement ")
                .append(formatMoney(apartment.fourGuestSupplement())).append(" EUR")
                .toString();
    }

    private String formatApartmentRate(SeasonalApartmentRate rate) {
        return rate.season() + " nightly price " + formatMoney(rate.nightlyPrice()) + " EUR";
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
