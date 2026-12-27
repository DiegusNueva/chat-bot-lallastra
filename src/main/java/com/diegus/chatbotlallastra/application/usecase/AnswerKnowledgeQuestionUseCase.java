package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.CatalogAccommodation;
import com.diegus.chatbotlallastra.domain.model.CatalogApartment;
import com.diegus.chatbotlallastra.domain.model.CatalogRoom;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.model.ReservationChannelPolicy;
import com.diegus.chatbotlallastra.domain.model.RoomConfiguration;
import com.diegus.chatbotlallastra.domain.model.SeasonalApartmentRate;
import com.diegus.chatbotlallastra.domain.model.SeasonalRoomRate;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import com.diegus.chatbotlallastra.domain.port.out.PropertyCatalogPort;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.time.LocalDate;
import java.text.Normalizer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class AnswerKnowledgeQuestionUseCase {
    private final KnowledgeSearchPort knowledgeSearch;
    private final ChatModelPort chatModel;
    private final ContactFallbackService fallbackService;
    private final PropertyCatalogPort propertyCatalog;
    private final PriceCalculationUseCase priceCalculation;

    public AnswerKnowledgeQuestionUseCase(
            KnowledgeSearchPort knowledgeSearch,
            ChatModelPort chatModel,
            ContactFallbackService fallbackService) {
        this(knowledgeSearch, chatModel, fallbackService, null, null);
    }

    public AnswerKnowledgeQuestionUseCase(
            KnowledgeSearchPort knowledgeSearch,
            ChatModelPort chatModel,
            ContactFallbackService fallbackService,
            PropertyCatalogPort propertyCatalog) {
        this(knowledgeSearch, chatModel, fallbackService, propertyCatalog,
                propertyCatalog == null ? null : new PriceCalculationUseCase(
                        propertyCatalog, new BigDecimal("0.10")));
    }

    public AnswerKnowledgeQuestionUseCase(
            KnowledgeSearchPort knowledgeSearch,
            ChatModelPort chatModel,
            ContactFallbackService fallbackService,
            PropertyCatalogPort propertyCatalog,
            PriceCalculationUseCase priceCalculation) {
        this.knowledgeSearch = Objects.requireNonNull(knowledgeSearch);
        this.chatModel = Objects.requireNonNull(chatModel);
        this.fallbackService = Objects.requireNonNull(fallbackService);
        this.propertyCatalog = propertyCatalog;
        this.priceCalculation = priceCalculation;
    }

    public GuestReply answer(String question, AccommodationId accommodation, Locale language) {
        return answer(question, accommodation, null, null, null, List.of(), language);
    }

    public GuestReply answer(
            String question,
            AccommodationId accommodation,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges,
            Locale language) {
        Objects.requireNonNull(language, "language must not be null");
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("Question must not be blank");
        }
        if (priceCalculation != null) {
            var priceReply = priceCalculation.answer(
                    question, accommodation, checkIn, checkOut, adults, childrenAges, language);
            if (priceReply.isPresent()) {
                return priceReply.orElseThrow();
            }
        }
        if (accommodation == null) {
            return clarification(language);
        }
        try {
            List<KnowledgeDocument> evidence = new ArrayList<>();
            boolean catalogQuestion = isCatalogQuestion(question);
            if (catalogQuestion) {
                evidence.addAll(catalogEvidence(accommodation, language));
                GuestReply directCatalogReply = directRoomConfigurationReply(question, accommodation, language);
                if (directCatalogReply != null) {
                    return directCatalogReply;
                }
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
                "capacidad", "capacity", "cama", "bed", "individual", "doble", "double",
                "triple", "booking", "mister plan", "reserv", "canal", "channel",
                "azul", "verde", "amarilla", "roja", "rosa", "ducha", "hidro",
                "golpeceri")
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
        String configurations = room.configurations().isEmpty()
                ? "no approved bed configuration"
                : room.configurations().stream()
                .map(this::formatRoomConfiguration)
                .collect(Collectors.joining(" | "));
        return new StringBuilder("Name: ").append(room.name())
                .append("; type: ").append(room.type())
                .append("; extra bed permitted: ").append(room.permitsExtraBed())
                .append("; configurations: ")
                .append(configurations)
                .append("; reservation channels: ")
                .append(room.channelPolicies().stream()
                        .map(this::formatChannelPolicy)
                        .collect(Collectors.joining(", ")))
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
                .append("; reservation channels: ")
                .append(apartment.channelPolicies().stream()
                        .map(this::formatChannelPolicy)
                        .collect(Collectors.joining(", ")))
                .append("; rates: ")
                .append(apartment.rates().stream()
                        .map(this::formatApartmentRate)
                        .collect(Collectors.joining(", ")))
                .append("; four-person supplement ")
                .append(formatMoney(apartment.fourGuestSupplement())).append(" EUR")
                .toString();
    }

    private String formatRoomConfiguration(RoomConfiguration configuration) {
        StringBuilder formatted = new StringBuilder()
                .append(configuration.context())
                .append(' ')
                .append(configuration.mode())
                .append("; capacity ")
                .append(configuration.capacity());
        if (configuration.bedCount() != null) {
            formatted.append("; beds ").append(configuration.bedCount());
        }
        if (configuration.bedWidthCm() != null) {
            formatted.append("; bed width ").append(configuration.bedWidthCm()).append(" cm");
        } else {
            formatted.append("; bed width not specified");
        }
        if (configuration.extraBed()) {
            formatted.append("; includes one extra bed");
        }
        return formatted.toString();
    }

    private String formatChannelPolicy(ReservationChannelPolicy policy) {
        String value = policy.channel() + "=" + (policy.reservable() ? "eligible" : "not eligible");
        return policy.reason() == null ? value : value + " (" + policy.reason() + ")";
    }

    private GuestReply directRoomConfigurationReply(
            String question,
            AccommodationId accommodation,
            Locale language) {
        if (propertyCatalog == null || !isRoomConfigurationQuestion(question)) {
            return null;
        }
        List<CatalogRoom> rooms = propertyCatalog.findRooms(accommodation);
        List<CatalogRoom> matchingRooms = rooms.stream()
                .filter(room -> containsToken(normalize(question), normalize(room.name())))
                .toList();
        if (matchingRooms.size() != 1) {
            return null;
        }
        CatalogRoom room = matchingRooms.getFirst();
        SourceAttribution source = new SourceAttribution(
                SourceType.PROPERTY_CATALOG,
                isSpanish(language) ? "Catálogo de alojamientos" : "Accommodation catalog",
                null);
        return new GuestReply(
                formatRoomConfigurationAnswer(room, language),
                List.of(source),
                true,
                false);
    }

    private boolean isRoomConfigurationQuestion(String question) {
        String normalized = normalize(question);
        return normalized.contains("como es")
                || normalized.contains("como puede ser")
                || normalized.contains("puede ser")
                || normalized.contains("configuracion")
                || normalized.contains("cama")
                || normalized.contains("bed")
                || normalized.contains("individual")
                || normalized.contains("doble")
                || normalized.contains("double")
                || normalized.contains("triple")
                || normalized.contains("supletoria")
                || normalized.contains("extra bed");
    }

    private String formatRoomConfigurationAnswer(CatalogRoom room, Locale language) {
        if (room.configurations().isEmpty()) {
            return isSpanish(language)
                    ? "No hay una configuración de cama aprobada para la habitación " + room.name() + "."
                    : "There is no approved bed configuration for the " + room.name() + " room.";
        }
        List<RoomConfiguration> catalogConfigurations = room.configurations().stream()
                .filter(configuration -> "CATALOG".equals(configuration.context()))
                .toList();
        List<RoomConfiguration> providerConfigurations = room.configurations().stream()
                .filter(configuration -> !"CATALOG".equals(configuration.context()))
                .toList();
        StringBuilder answer = new StringBuilder(isSpanish(language)
                ? "La habitación " + room.name() + " "
                : "The " + room.name() + " room ");
        if (!catalogConfigurations.isEmpty()) {
            answer.append(isSpanish(language) ? "puede ser " : "can be ")
                    .append(catalogConfigurations.stream()
                            .map(configuration -> formatRoomConfigurationDescription(configuration, language))
                            .collect(Collectors.joining(isSpanish(language) ? " o " : " or ")))
                    .append('.');
        }
        providerConfigurations.stream()
                .map(configuration -> formatRoomConfigurationForGuest(configuration, language))
                .forEach(configuration -> answer.append(' ').append(configuration));
        return answer.toString();
    }

    private String formatRoomConfigurationForGuest(RoomConfiguration configuration, Locale language) {
        boolean spanish = isSpanish(language);
        StringBuilder result = new StringBuilder();
        if ("MISTER_PLAN".equals(configuration.context())) {
            result.append(spanish ? "Para Mister Plan, " : "For Mister Plan, ");
        } else {
            result.append(spanish ? "puede ser " : "can be ");
        }
        result.append(formatRoomConfigurationDescription(configuration, language));
        return result.append('.').toString();
    }

    private String formatRoomConfigurationDescription(RoomConfiguration configuration, Locale language) {
        boolean spanish = isSpanish(language);
        StringBuilder result = new StringBuilder(formatMode(configuration.mode(), language));
        if (configuration.bedCount() != null && configuration.bedWidthCm() != null) {
            result.append(spanish ? " con " : " with ")
                    .append(formatBedCount(configuration.bedCount(), language))
                    .append(spanish ? " de " : " of ")
                    .append(formatBedWidth(configuration.bedWidthCm(), language));
        }
        if (configuration.extraBed()) {
            result.append(spanish ? " y una cama supletoria" : " and one extra bed");
        }
        return result.toString();
    }

    private String formatMode(String mode, Locale language) {
        if (!isSpanish(language)) {
            return switch (mode) {
                case "INDIVIDUAL" -> "individual";
                case "DOBLE" -> "double";
                case "TRIPLE" -> "triple";
                default -> mode.toLowerCase(Locale.ROOT);
            };
        }
        return switch (mode) {
            case "INDIVIDUAL" -> "individual";
            case "DOBLE" -> "doble";
            case "TRIPLE" -> "triple";
            default -> mode.toLowerCase(Locale.ROOT);
        };
    }

    private String formatBedCount(int count, Locale language) {
        if (!isSpanish(language)) {
            return count == 1 ? "one bed" : count + " beds";
        }
        return switch (count) {
            case 1 -> "una cama";
            case 2 -> "dos camas";
            case 3 -> "tres camas";
            default -> count + " camas";
        };
    }

    private String formatBedWidth(int widthCm, Locale language) {
        String metres = String.format(
                Locale.ROOT,
                "%.2f",
                widthCm / 100.0).replace('.', isSpanish(language) ? ',' : '.');
        return metres + " m";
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

    private boolean containsToken(String normalizedMessage, String normalizedValue) {
        return normalizedMessage.equals(normalizedValue)
                || normalizedMessage.startsWith(normalizedValue + " ")
                || normalizedMessage.endsWith(" " + normalizedValue)
                || normalizedMessage.contains(" " + normalizedValue + " ");
    }

    private String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }
}
