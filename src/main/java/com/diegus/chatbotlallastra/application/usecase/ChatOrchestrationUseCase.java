package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.BookingDestination;
import com.diegus.chatbotlallastra.domain.model.ConversationSession;
import com.diegus.chatbotlallastra.domain.model.GuestIntent;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.ReservationPolicyOutcome;
import com.diegus.chatbotlallastra.domain.model.ReservationPolicyRequest;
import com.diegus.chatbotlallastra.domain.model.ReservationPolicyResult;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.IntentClassificationPort;

import java.time.LocalDate;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

public final class ChatOrchestrationUseCase {
    private static final Pattern BOOKING_RESERVATION_REQUEST = Pattern.compile(
            "\\bbooking\\b.{0,80}\\b(reserv\\p{L}*|book)\\b|"
                    + "\\b(reserv\\p{L}*|book)\\b.{0,80}\\bbooking\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final String BOOKING_NOTICE_ES =
            "Las reservas realizadas a través de Booking tienen un suplemento adicional de 5 €.";
    private static final String BOOKING_NOTICE_EN =
            "Reservations made through Booking have an additional €5 surcharge.";

    private final IntentClassificationPort intentClassification;
    private final ConversationContextService contextService;
    private final AnswerKnowledgeQuestionUseCase knowledgeUseCase;
    private final CheckAvailabilityUseCase availabilityUseCase;
    private final AnswerMixedQuestionUseCase mixedQuestionUseCase;
    private final AssistantSafetyPolicy safetyPolicy;
    private final ReservationPolicyUseCase reservationPolicyUseCase;
    private final ContactFallbackService contactFallbackService;

    public ChatOrchestrationUseCase(
            IntentClassificationPort intentClassification,
            ConversationContextService contextService,
            AnswerKnowledgeQuestionUseCase knowledgeUseCase,
            CheckAvailabilityUseCase availabilityUseCase,
            AnswerMixedQuestionUseCase mixedQuestionUseCase) {
        this(intentClassification, contextService, knowledgeUseCase, availabilityUseCase,
                mixedQuestionUseCase, new AssistantSafetyPolicy(), null, null);
    }

    public ChatOrchestrationUseCase(
            IntentClassificationPort intentClassification,
            ConversationContextService contextService,
            AnswerKnowledgeQuestionUseCase knowledgeUseCase,
            CheckAvailabilityUseCase availabilityUseCase,
            AnswerMixedQuestionUseCase mixedQuestionUseCase,
            AssistantSafetyPolicy safetyPolicy) {
        this(intentClassification, contextService, knowledgeUseCase, availabilityUseCase,
                mixedQuestionUseCase, safetyPolicy, null, null);
    }

    public ChatOrchestrationUseCase(
            IntentClassificationPort intentClassification,
            ConversationContextService contextService,
            AnswerKnowledgeQuestionUseCase knowledgeUseCase,
            CheckAvailabilityUseCase availabilityUseCase,
            AnswerMixedQuestionUseCase mixedQuestionUseCase,
            AssistantSafetyPolicy safetyPolicy,
            ReservationPolicyUseCase reservationPolicyUseCase,
            ContactFallbackService contactFallbackService) {
        this.intentClassification = Objects.requireNonNull(intentClassification);
        this.contextService = Objects.requireNonNull(contextService);
        this.knowledgeUseCase = Objects.requireNonNull(knowledgeUseCase);
        this.availabilityUseCase = Objects.requireNonNull(availabilityUseCase);
        this.mixedQuestionUseCase = Objects.requireNonNull(mixedQuestionUseCase);
        this.safetyPolicy = Objects.requireNonNull(safetyPolicy);
        this.reservationPolicyUseCase = reservationPolicyUseCase;
        this.contactFallbackService = contactFallbackService;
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

        if (reservationPolicyUseCase != null) {
            Optional<ReservationPolicyResult> policy = reservationPolicyUseCase.evaluate(
                    new ReservationPolicyRequest(sessionId, message, accommodation, context));
            if (policy.isPresent() && shouldRenderPolicy(policy.orElseThrow(), context)) {
                return renderPolicy(policy.orElseThrow(), language);
            }
        }

        GuestReply reply = switch (intent.type()) {
            case INFORMATION -> answerInformation(message, context, language);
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
        return isBookingReservationRequest(message)
                ? appendBookingNotice(reply, language)
                : reply;
    }

    private GuestReply answerInformation(
            String message,
            ConversationSession context,
            Locale language) {
        if (context.arrivalDate() == null && context.departureDate() == null
                && context.adults() == null && context.childrenAges().isEmpty()) {
            return knowledgeUseCase.answer(message, context.accommodation(), language);
        }
        return knowledgeUseCase.answer(
                message, context.accommodation(), context.arrivalDate(), context.departureDate(),
                context.adults(), context.childrenAges(), language);
    }

    private boolean shouldRenderPolicy(
            ReservationPolicyResult policy,
            ConversationSession context) {
        if (policy.roomName() != null || policy.outcome() == ReservationPolicyOutcome.NEEDS_CLARIFICATION) {
            return true;
        }
        return policy.outcome() == ReservationPolicyOutcome.ACCOMMODATION_ONLY
                && context.arrivalDate() == null
                && context.departureDate() == null;
    }

    private GuestReply renderPolicy(ReservationPolicyResult policy, Locale language) {
        SourceAttribution catalogSource = new SourceAttribution(
                SourceType.PROPERTY_CATALOG,
                isSpanish(language) ? "Catálogo de alojamientos" : "Accommodation catalog",
                null);
        return switch (policy.outcome()) {
            case NEEDS_CLARIFICATION -> new GuestReply(
                    clarificationForPolicy(policy, language), List.of(), false, false);
            case NOT_RESERVABLE -> new GuestReply(
                    notReservable(policy.roomName(), language),
                    List.of(catalogSource),
                    true,
                    false);
            case DIRECT_CONTACT -> directContactReply(policy.roomName(), catalogSource, language);
            case BOOKING_ELIGIBLE -> bookingReply(policy, catalogSource, language);
            case ACCOMMODATION_ONLY -> policy.accommodation() == null
                    ? clarification(language)
                    : new GuestReply(bookingRoomList(language), List.of(catalogSource), true, false);
        };
    }

    private GuestReply directContactReply(
            String room,
            SourceAttribution catalogSource,
            Locale language) {
        String contact = contactFallbackService == null
                ? (isSpanish(language)
                ? "contacta directamente con el alojamiento."
                : "contact the accommodation directly.")
                : contactFallbackService.createFallbackMessage(language);
        boolean fallback = contactFallbackService == null
                || !contactFallbackService.hasConfiguredOptions();
        String answer = isSpanish(language)
                ? "La " + room + " no se puede reservar por Booking; debes gestionarla por contacto directo. "
                + contact
                : room + " cannot be reserved through Booking; it must be arranged by direct contact. " + contact;
        return new GuestReply(answer, List.of(catalogSource), !fallback, fallback);
    }

    private GuestReply bookingReply(
            ReservationPolicyResult policy,
            SourceAttribution catalogSource,
            Locale language) {
        String room = policy.roomName();
        StringBuilder answer = new StringBuilder(isSpanish(language)
                ? "La " + room + " es elegible para reservar por Booking, pero esto no confirma disponibilidad para "
                + "las fechas solicitadas."
                : room + " is eligible for the Booking route, but this does not confirm availability for the "
                + "requested dates.");
        if (policy.reasons().contains("MISTER_PLAN_TRIPLE_EXTRA_BED")) {
            answer.append(isSpanish(language)
                    ? " Para tres personas, Mister Plan la representa como una doble más una cama supletoria; "
                    + "Mister Plan no está disponible ahora."
                    : " For three guests, Mister Plan represents it as a double plus one extra bed; Mister Plan "
                    + "is not available right now.");
        }
        BookingDestination destination = policy.destination();
        if (destination.kind() != BookingDestination.Kind.NONE) {
            answer.append(isSpanish(language)
                    ? " Consulta el siguiente destino de Booking: "
                    : " Use this Booking destination: ")
                    .append(destination.url());
            return new GuestReply(answer.toString(), List.of(catalogSource), true, false);
        }

        boolean fallback = contactFallbackService == null
                || !contactFallbackService.hasConfiguredOptions();
        String contact = contactFallbackService == null
                ? (isSpanish(language)
                ? "Ponte en contacto directamente con el alojamiento."
                : "Please contact the accommodation directly.")
                : contactFallbackService.createFallbackMessage(language);
        answer.append(isSpanish(language)
                ? " No hay un destino de Booking configurado; "
                : " No Booking destination is configured; ")
                .append(contact);
        return new GuestReply(answer.toString(), List.of(catalogSource), !fallback, fallback);
    }

    private String clarificationForPolicy(ReservationPolicyResult policy, Locale language) {
        if (policy.reasons().contains("UNKNOWN_ROOM")) {
            return isSpanish(language)
                    ? "No reconozco esa habitación. Indícame si te refieres a Azul, Verde, Amarilla, Roja, Rosa, "
                    + "Ducha, Hidro o al apartamento Golpeceri."
                    : "I do not recognize that room. Please specify Azul, Verde, Amarilla, Roja, Rosa, Ducha, "
                    + "Hidro, or the Golpeceri apartment.";
        }
        return isSpanish(language)
                ? "¿Puedes confirmar si te refieres al Hotel Rural o a los Apartamentos La Llastra de Garaña?"
                : "Which accommodation do you mean: Hotel Rural or Apartamentos La Llastra de Garaña?";
    }

    private String notReservable(String room, Locale language) {
        return isSpanish(language)
                ? "La " + room + " no se puede reservar por Booking ni por ningún otro canal."
                : room + " cannot be reserved through Booking or any other channel.";
    }

    private String bookingRoomList(Locale language) {
        return isSpanish(language)
                ? "Las habitaciones del hotel elegibles para Booking son Azul, Verde, Amarilla, Roja y Ducha."
                : "The hotel rooms eligible for Booking are Azul, Verde, Amarilla, Roja, and Ducha.";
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

    private boolean isBookingReservationRequest(String message) {
        String normalized = Normalizer.normalize(message, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
        return BOOKING_RESERVATION_REQUEST.matcher(normalized).find();
    }

    private GuestReply appendBookingNotice(GuestReply reply, Locale language) {
        String notice = isSpanish(language) ? BOOKING_NOTICE_ES : BOOKING_NOTICE_EN;
        return new GuestReply(
                reply.answer() + "\n\n" + notice,
                reply.sources(),
                reply.grounded(),
                reply.fallback(),
                reply.confirmationRequired());
    }
}
