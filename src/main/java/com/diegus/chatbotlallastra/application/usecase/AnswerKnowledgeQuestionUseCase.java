package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.AccommodationFact;
import com.diegus.chatbotlallastra.domain.model.CatalogAccommodation;
import com.diegus.chatbotlallastra.domain.model.CatalogApartment;
import com.diegus.chatbotlallastra.domain.model.CatalogRoom;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.GuestInformationCatalog;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.model.NearbyRecommendation;
import com.diegus.chatbotlallastra.domain.model.RecommendationKind;
import com.diegus.chatbotlallastra.domain.model.RecommendationLabel;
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
import java.util.Optional;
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
        Objects.requireNonNull(language, "language must not be null");
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("Question must not be blank");
        }
        if (priceCalculation != null) {
            var priceReply = priceCalculation.answer(
                    question, accommodation, checkIn, checkOut, adults, childrenAges, extraBed, language);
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
                Optional<GuestInformationCatalog> guestInformation = loadGuestInformation(accommodation);
                if (isUnsupportedPetCondition(question)) {
                    return fallback(language);
                }
                evidence.addAll(catalogEvidence(accommodation, language, guestInformation));
                GuestReply directGuestInformation = directGuestInformationReply(
                        question, accommodation, guestInformation, language);
                if (directGuestInformation != null) {
                    return directGuestInformation;
                }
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
                "azul", "verde", "amarilla", "roja", "ducha", "hidro",
                "mascot", "pet", "estancia", "stay", "noches", "nights",
                "cancel", "importe", "minimum reservation", "desayuno", "breakfast",
                "fumar", "fumador", "tabaco", "cigarrillo", "smoke", "smoking", "cigarette",
                "entrada", "salida", "check in", "check-in", "check out", "check-out",
                "llegada", "arrival", "after 20", "late arrival", "arrive late",
                "horario", "schedule", "llave", "key", "cajetin",
                "fiber", "fibra", "internet", "wifi", "aparcam", "parking", "taxi",
                "servicio", "services", "service",
                "transporte", "transport", "tren", "train", "alsa", "restaurante",
                "restaurant", "comer", "eat", "cenar", "dinner", "bar", "playa", "beach",
                "bufon", "cerca", "nearby", "recomend")
                .anyMatch(normalized::contains)
                || isLateArrivalQuestion(normalized);
    }

    private List<KnowledgeDocument> catalogEvidence(
            AccommodationId accommodation,
            Locale language,
            Optional<GuestInformationCatalog> guestInformation) {
        if (propertyCatalog == null) {
            return List.of();
        }
        var catalogAccommodation = propertyCatalog.findAccommodation(accommodation);
        var rooms = propertyCatalog.findRooms(accommodation);
        var apartments = propertyCatalog.findApartments(accommodation);
        if (catalogAccommodation.isEmpty()
                || (rooms.isEmpty() && apartments.isEmpty() && guestInformation.isEmpty())) {
            return List.of();
        }

        String content = formatCatalogEvidence(
                catalogAccommodation.orElseThrow(), rooms, apartments, guestInformation, language);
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
            Optional<GuestInformationCatalog> guestInformation,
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
        guestInformation.ifPresent(information -> appendGuestInformationEvidence(
                evidence, information, language));
        evidence.append(isSpanish(language)
        ? "\nCatalog rules: dated quotes use the configured season calendar and show"
                + " base rates, supplements, VAT and the final total separately."
        : "\nCatalog rules: dated quotes use the configured season calendar and show"
                + " base rates, supplements, VAT and the final total separately.");
        return evidence.toString();
    }

    private Optional<GuestInformationCatalog> loadGuestInformation(AccommodationId accommodation) {
        if (propertyCatalog == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(propertyCatalog.findGuestInformation(accommodation))
                .orElse(Optional.empty());
    }

    private void appendGuestInformationEvidence(
            StringBuilder evidence,
            GuestInformationCatalog information,
            Locale language) {
        evidence.append("\nGuest information version: ").append(information.version().version());
        if (!information.facts().isEmpty()) {
            evidence.append("\nGuest facts:");
            information.facts().forEach(fact -> evidence.append("\n- ")
                    .append(fact.title(language)).append(": ").append(fact.content(language)));
        }
        if (!information.recommendations().isEmpty()) {
            evidence.append("\nNearby recommendations:");
            information.recommendations().forEach(recommendation -> evidence.append("\n- ")
                    .append(formatRecommendation(recommendation, language)));
        }
    }

    private GuestReply directGuestInformationReply(
            String question,
            AccommodationId accommodation,
            Optional<GuestInformationCatalog> guestInformation,
            Locale language) {
        if (guestInformation.isEmpty() || !isGuestInformationQuestion(question)) {
            return null;
        }
        GuestInformationCatalog information = guestInformation.orElseThrow();
        List<AccommodationFact> facts = selectFacts(
                question,
                information.facts().stream()
                        .filter(fact -> fact.scope().includes(accommodation))
                        .toList());
        List<NearbyRecommendation> recommendations = selectRecommendations(
                question,
                information.recommendations().stream()
                        .filter(recommendation -> recommendation.accommodation() == accommodation)
                        .toList());
        if (facts.isEmpty() && recommendations.isEmpty()) {
            return null;
        }

        StringBuilder answer = new StringBuilder();
        facts.forEach(fact -> appendLine(answer, fact.title(language) + ": " + fact.content(language)));
        recommendations.forEach(recommendation ->
                appendLine(answer, formatRecommendation(recommendation, language)));
        SourceAttribution source = new SourceAttribution(
                SourceType.PROPERTY_CATALOG,
                isSpanish(language) ? "Catálogo de alojamientos" : "Accommodation catalog",
                null);
        return new GuestReply(answer.toString().strip(), List.of(source), true, false);
    }

    private boolean isGuestInformationQuestion(String question) {
        String normalized = normalize(question);
        return normalized.contains("mascot")
                || normalized.contains("pet")
                || isSmokingQuestion(normalized)
                || normalized.contains("estancia")
                || normalized.contains("minimum stay")
                || normalized.contains("noches")
                || normalized.contains("nights")
                || normalized.contains("cancel")
                || normalized.contains("importe")
                || normalized.contains("reservation amount")
                || normalized.contains("desayuno")
                || normalized.contains("breakfast")
                || normalized.contains("entrada")
                || normalized.contains("salida")
                || normalized.contains("check in")
                || normalized.contains("check out")
                || normalized.contains("llegada")
                || normalized.contains("arrival")
                || isLateArrivalQuestion(normalized)
                || normalized.contains("horario")
                || normalized.contains("schedule")
                || normalized.contains("servicio")
                || normalized.contains("services")
                || normalized.contains("service")
                || normalized.contains("llave")
                || normalized.contains("key")
                || normalized.contains("cajetin")
                || normalized.contains("fibra")
                || normalized.contains("fiber")
                || normalized.contains("internet")
                || normalized.contains("wifi")
                || normalized.contains("aparcam")
                || normalized.contains("parking")
                || normalized.contains("taxi")
                || normalized.contains("transporte")
                || normalized.contains("transport")
                || normalized.contains("restaurante")
                || normalized.contains("restaurant")
                || normalized.contains("comer")
                || normalized.contains("eat")
                || normalized.contains("cenar")
                || normalized.contains("dinner")
                || normalized.contains("playa")
                || normalized.contains("beach")
                || normalized.contains("bufon")
                || normalized.contains("cerca")
                || normalized.contains("nearby")
                || normalized.contains("recomend");
    }

    private boolean isUnsupportedPetCondition(String question) {
        String normalized = normalize(question);
        boolean asksAboutPets = normalized.contains("mascot") || normalized.contains("pet");
        boolean hasUnsupportedCount = normalized.matches(".*\\b(?:2|dos|tres|three|two)\\b.*\\b(?:mascot|pet)")
                || normalized.contains("mas de una")
                || normalized.contains("more than one");
        boolean mentionsSevenKilograms = normalized.matches(".*\\b7\\s*(?:kg|kilos|kilograms?)\\b.*");
        boolean allowsStrictUnderSeven = normalized.contains("menos de 7")
                || normalized.contains("under 7")
                || normalized.contains("less than 7");
        return asksAboutPets && (hasUnsupportedCount || (mentionsSevenKilograms && !allowsStrictUnderSeven));
    }

    private List<AccommodationFact> selectFacts(
            String question,
            List<AccommodationFact> facts) {
        String normalized = normalize(question);
        boolean policy = normalized.contains("mascot")
                || normalized.contains("pet")
                || isSmokingQuestion(normalized)
                || normalized.contains("estancia")
                || normalized.contains("minimum stay")
                || normalized.contains("noches")
                || normalized.contains("nights")
                || normalized.contains("cancel")
                || normalized.contains("importe")
                || normalized.contains("reservation amount");
        boolean schedule = normalized.contains("entrada")
                || normalized.contains("salida")
                || normalized.contains("check in")
                || normalized.contains("check out")
                || normalized.contains("llegada")
                || normalized.contains("arrival")
                || isLateArrivalQuestion(normalized)
                || normalized.contains("horario")
                || normalized.contains("schedule");
        boolean service = normalized.contains("desayuno")
                || normalized.contains("breakfast")
                || normalized.contains("llave")
                || normalized.contains("key")
                || normalized.contains("cajetin")
                || normalized.contains("fibra")
                || normalized.contains("fiber")
                || normalized.contains("internet")
                || normalized.contains("wifi")
                || normalized.contains("aparcam")
                || normalized.contains("parking")
                || normalized.contains("servicio")
                || normalized.contains("service");
        boolean transport = normalized.contains("taxi")
                || normalized.contains("transporte")
                || normalized.contains("transport")
                || normalized.contains("tren")
                || normalized.contains("train")
                || normalized.contains("alsa");
        return facts.stream()
                .filter(fact -> factMatchesQuestion(fact, normalized, policy, schedule, service, transport))
                .toList();
    }

    private boolean factMatchesQuestion(
            AccommodationFact fact,
            String normalized,
            boolean policy,
            boolean schedule,
            boolean service,
            boolean transport) {
        if (normalized.contains("mascot") || normalized.contains("pet")) {
            return fact.key().endsWith("_pets");
        }
        if (isSmokingQuestion(normalized)) {
            return fact.key().equals("smoking_policy");
        }
        if (normalized.contains("cancel")) {
            return fact.key().equals("free_cancellation");
        }
        if (normalized.contains("importe") || normalized.contains("reservation amount")) {
            return fact.key().equals("minimum_reservation_amount");
        }
        if (normalized.contains("estancia") || normalized.contains("minimum stay")
                || normalized.contains("noches") || normalized.contains("nights")) {
            return fact.key().equals("minimum_stay_high_season");
        }
        if (schedule) {
            if (isLateArrivalQuestion(normalized)) {
                return fact.key().equals("hotel_late_arrival");
            }
            if (normalized.contains("llave") || normalized.contains("key")
                    || normalized.contains("cajetin")) {
                return fact.key().equals("apartments_key_box");
            }
            boolean genericSchedule = normalized.contains("horario")
                    || normalized.contains("schedule");
            boolean wantsCheckIn = normalized.contains("entrada")
                    || normalized.contains("check in")
                    || normalized.contains("llegada")
                    || normalized.contains("arrival")
                    || genericSchedule;
            boolean wantsCheckOut = normalized.contains("salida")
                    || normalized.contains("check out");
            if (genericSchedule || (wantsCheckIn && wantsCheckOut)) {
                return fact.key().endsWith("_check_in") || fact.key().endsWith("_check_out");
            }
            if (wantsCheckIn) {
                return fact.key().endsWith("_check_in");
            }
            if (wantsCheckOut) {
                return fact.key().endsWith("_check_out");
            }
        }
        if (service) {
            if (normalized.contains("desayuno") || normalized.contains("breakfast")) {
                return fact.key().endsWith("_breakfast");
            }
            if (normalized.contains("fibra") || normalized.contains("fiber")
                    || normalized.contains("internet") || normalized.contains("wifi")) {
                return fact.key().equals("fiber_optic_internet");
            }
            if (normalized.contains("aparcam") || normalized.contains("parking")) {
                return fact.key().equals("free_adjacent_parking");
            }
            if (normalized.contains("servicio") || normalized.contains("service")) {
                return fact.category() == com.diegus.chatbotlallastra.domain.model.GuestInformationCategory.SERVICE;
            }
        }
        if (transport) {
            return fact.key().equals("hotel_transport");
        }
        if (policy) {
            return fact.category() == com.diegus.chatbotlallastra.domain.model.GuestInformationCategory.POLICY;
        }
        return false;
    }

    private boolean isLateArrivalQuestion(String normalized) {
        return normalized.contains("after 20")
                || normalized.contains("despues de las 20")
                || normalized.contains("late arrival")
                || normalized.contains("arrive late")
                || normalized.contains("llegar tarde")
                || normalized.contains("llego tarde")
                || normalized.contains("llegada tarde")
                || normalized.contains("mas tarde");
    }

    private boolean isSmokingQuestion(String normalized) {
        return normalized.contains("fumar")
                || normalized.contains("fumador")
                || normalized.contains("tabaco")
                || normalized.contains("cigarrillo")
                || normalized.contains("smok")
                || normalized.contains("cigarette");
    }

    private List<NearbyRecommendation> selectRecommendations(
            String question,
            List<NearbyRecommendation> recommendations) {
        String normalized = normalize(question);
        RecommendationKind kind = null;
        if (normalized.contains("restaurante") || normalized.contains("restaurant")
                || normalized.contains("comer") || normalized.contains("eat")
                || normalized.contains("cenar") || normalized.contains("dinner")
                || normalized.contains("bar")) {
            kind = RecommendationKind.RESTAURANT;
        } else if (normalized.contains("playa") || normalized.contains("beach")) {
            kind = RecommendationKind.BEACH;
        } else if (normalized.contains("bufon") || normalized.contains("attraction")
                || normalized.contains("atraccion")) {
            kind = RecommendationKind.ATTRACTION;
        } else if (normalized.contains("cerca") || normalized.contains("nearby")
                || normalized.contains("recomend")) {
            return recommendations;
        }
        if (kind == null) {
            return List.of();
        }
        RecommendationKind selectedKind = kind;
        return recommendations.stream()
                .filter(recommendation -> recommendation.kind() == selectedKind)
                .toList();
    }

    private String formatRecommendation(NearbyRecommendation recommendation, Locale language) {
        StringBuilder result = new StringBuilder(recommendation.name())
                .append(": ").append(recommendation.description(language));
        if (recommendation.walkingMinutes() != null) {
            result.append(isSpanish(language)
                    ? " Aproximadamente a " + recommendation.walkingMinutes() + " minutos andando."
                    : " Approximately a " + recommendation.walkingMinutes() + "-minute walk away.");
        }
        if (recommendation.label() != null) {
            result.append(isSpanish(language) ? " [" : " [")
                    .append(formatRecommendationLabel(recommendation.label(), language))
                    .append(']');
        }
        if (recommendation.locationContext() != null
                && !recommendation.description(language).contains(recommendation.locationContext())) {
            result.append(isSpanish(language)
                    ? " Ubicación: " + recommendation.locationContext() + "."
                    : " Location: " + recommendation.locationContext() + ".");
        }
        return result.toString();
    }

    private String formatRecommendationLabel(RecommendationLabel label, Locale language) {
        if (!isSpanish(language)) {
            return label == RecommendationLabel.HOTEL_RECOMMENDATION
                    ? "hotel recommendation" : "special recommendation";
        }
        return label == RecommendationLabel.HOTEL_RECOMMENDATION
                ? "recomendación del hotel" : "recomendación especial";
    }

    private void appendLine(StringBuilder answer, String line) {
        if (!answer.isEmpty()) {
            answer.append('\n');
        }
        answer.append(line);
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
        return rate.season() + " nightly price " + formatMoney(rate.nightlyPrice())
                + " EUR; extra-bed supplement " + formatMoney(rate.extraBedSupplement()) + " EUR";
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
