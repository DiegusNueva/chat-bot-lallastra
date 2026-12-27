package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.BookingDestination;
import com.diegus.chatbotlallastra.domain.model.BookingRedirectionRequest;
import com.diegus.chatbotlallastra.domain.model.CatalogApartment;
import com.diegus.chatbotlallastra.domain.model.CatalogRoom;
import com.diegus.chatbotlallastra.domain.model.ConversationSession;
import com.diegus.chatbotlallastra.domain.model.ReservationChannel;
import com.diegus.chatbotlallastra.domain.model.ReservationChannelPolicy;
import com.diegus.chatbotlallastra.domain.model.ReservationPolicyOutcome;
import com.diegus.chatbotlallastra.domain.model.ReservationPolicyRequest;
import com.diegus.chatbotlallastra.domain.model.ReservationPolicyResult;
import com.diegus.chatbotlallastra.domain.port.out.BookingRedirectionPort;
import com.diegus.chatbotlallastra.domain.port.out.PropertyCatalogPort;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

public final class ReservationPolicyUseCase {
    private static final Pattern RESERVATION_LANGUAGE = Pattern.compile(
            "\\b(reserv\\p{L}*|booking|mister\\s+plan|disponib\\p{L}*|availability|available|book)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern ROOM_LANGUAGE = Pattern.compile(
            "\\b(habitaci[oó]n(?:es)?|room(?:s)?|apartamento(?:s)?|apartment(?:s)?)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern SPECIFIC_UNIT_AVAILABILITY = Pattern.compile(
            "\\b(?:disponib\\p{L}*|available)\\s+(?:(?:la|el|the)\\s+)?([\\p{L}\\p{N}]+)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern SPECIFIC_UNIT_RESERVATION = Pattern.compile(
            "\\breserv\\p{L}*\\s+(?:la|el|the)\\s+([\\p{L}\\p{N}]+)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Set<String> GENERIC_ACCOMMODATION_TERMS = Set.of(
            "hotel", "apartamento", "apartamentos", "habitacion", "habitaciones",
            "room", "rooms");
    private static final List<UnitProfile> STATIC_PROFILES = List.of(
            new UnitProfile("Azul", AccommodationId.HOTEL_RURAL, true, false, false, false),
            new UnitProfile("Verde", AccommodationId.HOTEL_RURAL, true, false, false, false),
            new UnitProfile("Amarilla", AccommodationId.HOTEL_RURAL, true, false, false, false),
            new UnitProfile("Roja", AccommodationId.HOTEL_RURAL, true, false, false, false),
            new UnitProfile("Ducha", AccommodationId.HOTEL_RURAL, true, true, false, false),
            new UnitProfile("Hidro", AccommodationId.HOTEL_RURAL, false, false, true, false));

    private final PropertyCatalogPort propertyCatalog;
    private final BookingRedirectionPort bookingRedirection;

    public ReservationPolicyUseCase(BookingRedirectionPort bookingRedirection) {
        this(null, bookingRedirection);
    }

    public ReservationPolicyUseCase(
            PropertyCatalogPort propertyCatalog,
            BookingRedirectionPort bookingRedirection) {
        this.propertyCatalog = propertyCatalog;
        this.bookingRedirection = Objects.requireNonNull(bookingRedirection);
    }

    public Optional<ReservationPolicyResult> evaluate(ReservationPolicyRequest request) {
        Objects.requireNonNull(request, "request must not be null");
        String normalizedMessage = normalize(request.guestMessage());
        if (!RESERVATION_LANGUAGE.matcher(normalizedMessage).find()) {
            return Optional.empty();
        }

        List<UnitProfile> namedProfiles = STATIC_PROFILES.stream()
                .filter(profile -> containsToken(normalizedMessage, profile.name()))
                .toList();
        if (namedProfiles.size() > 1) {
            return Optional.of(clarification(request, "AMBIGUOUS_ROOM"));
        }
        if (namedProfiles.isEmpty()) {
            if (ROOM_LANGUAGE.matcher(normalizedMessage).find()
                    && !normalizedMessage.contains("habitaciones")
                    && !normalizedMessage.contains("rooms")
                    && !normalizedMessage.contains("apartamentos")
                    && !normalizedMessage.contains("apartments")) {
                return Optional.of(clarification(request, "UNKNOWN_ROOM"));
            }
            if (looksLikeSpecificUnit(normalizedMessage)) {
                return Optional.of(clarification(request, "UNKNOWN_ROOM"));
            }
            AccommodationId accommodation = effectiveAccommodation(request);
            if (accommodation == null) {
                return Optional.of(new ReservationPolicyResult(
                        ReservationPolicyOutcome.ACCOMMODATION_ONLY,
                        null,
                        null,
                        BookingDestination.none(BookingDestination.Reason.MISSING),
                        List.of("ACCOMMODATION_LEVEL")));
            }
            return Optional.of(new ReservationPolicyResult(
                    ReservationPolicyOutcome.ACCOMMODATION_ONLY,
                    accommodation,
                    null,
                    BookingDestination.none(BookingDestination.Reason.MISSING),
                    List.of("ACCOMMODATION_LEVEL")));
        }

        UnitProfile profile = namedProfiles.getFirst();
        AccommodationId requestedAccommodation = effectiveAccommodation(request);
        if (requestedAccommodation != null && requestedAccommodation != profile.accommodation()) {
            return Optional.of(clarification(request, "ACCOMMODATION_CONFLICT"));
        }

        UnitProfile catalogProfile = findCatalogProfile(profile);
        if (catalogProfile != null) {
            profile = catalogProfile;
        }
        BookingDestination destination = profile.bookingEligible()
                ? bookingRedirection.resolve(new BookingRedirectionRequest(profile.name(), language(request)))
                : BookingDestination.none(BookingDestination.Reason.MISSING);

        if (profile.notReservable()) {
            return Optional.of(new ReservationPolicyResult(
                    ReservationPolicyOutcome.NOT_RESERVABLE,
                    profile.accommodation(),
                    profile.name(),
                    BookingDestination.none(BookingDestination.Reason.MISSING),
                    List.of("NOT_RESERVABLE")));
        }
        if (profile.directOnly()) {
            return Optional.of(new ReservationPolicyResult(
                    ReservationPolicyOutcome.DIRECT_CONTACT,
                    profile.accommodation(),
                    profile.name(),
                    BookingDestination.none(BookingDestination.Reason.MISSING),
                    List.of("DIRECT_ONLY")));
        }

        List<String> reasons = profile.ducha()
                ? List.of("BOOKING_ELIGIBLE", "MISTER_PLAN_TRIPLE_EXTRA_BED")
                : List.of("BOOKING_ELIGIBLE");
        return Optional.of(new ReservationPolicyResult(
                ReservationPolicyOutcome.BOOKING_ELIGIBLE,
                profile.accommodation(),
                profile.name(),
                destination,
                reasons));
    }

    private UnitProfile findCatalogProfile(UnitProfile fallback) {
        if (propertyCatalog == null) {
            return fallback;
        }
        List<UnitProfile> profiles = fallback.accommodation() == AccommodationId.HOTEL_RURAL
                ? propertyCatalog.findRooms(AccommodationId.HOTEL_RURAL).stream()
                .filter(room -> !room.channelPolicies().isEmpty())
                .map(this::toProfile)
                .toList()
                : propertyCatalog.findApartments(AccommodationId.APARTAMENTOS).stream()
                .filter(apartment -> !apartment.channelPolicies().isEmpty())
                .map(this::toProfile)
                .toList();
        return profiles.stream()
                .filter(profile -> normalize(profile.name()).equals(normalize(fallback.name())))
                .findFirst()
                .orElse(fallback);
    }

    private UnitProfile toProfile(CatalogRoom room) {
        boolean booking = policy(room.channelPolicies(), ReservationChannel.BOOKING);
        boolean direct = policy(room.channelPolicies(), ReservationChannel.DIRECT);
        boolean noRoute = !booking && !direct
                && !policy(room.channelPolicies(), ReservationChannel.MISTER_PLAN);
        boolean ducha = "Ducha".equalsIgnoreCase(room.name());
        return new UnitProfile(room.name(), AccommodationId.HOTEL_RURAL, booking, ducha, direct, noRoute);
    }

    private UnitProfile toProfile(CatalogApartment apartment) {
        boolean booking = policy(apartment.channelPolicies(), ReservationChannel.BOOKING);
        boolean direct = policy(apartment.channelPolicies(), ReservationChannel.DIRECT);
        boolean noRoute = !booking && !direct
                && !policy(apartment.channelPolicies(), ReservationChannel.MISTER_PLAN);
        return new UnitProfile(apartment.name(), AccommodationId.APARTAMENTOS, booking, false, direct, noRoute);
    }

    private boolean policy(List<ReservationChannelPolicy> policies, ReservationChannel channel) {
        return policies.stream()
                .filter(policy -> policy.channel() == channel)
                .map(ReservationChannelPolicy::reservable)
                .findFirst()
                .orElse(false);
    }

    private ReservationPolicyResult clarification(ReservationPolicyRequest request, String reason) {
        return new ReservationPolicyResult(
                ReservationPolicyOutcome.NEEDS_CLARIFICATION,
                effectiveAccommodation(request),
                null,
                BookingDestination.none(BookingDestination.Reason.MISSING),
                List.of(reason));
    }

    private AccommodationId effectiveAccommodation(ReservationPolicyRequest request) {
        if (request.accommodation() != null) {
            return request.accommodation();
        }
        ConversationSession context = request.context();
        return context == null ? null : context.accommodation();
    }

    private Locale language(ReservationPolicyRequest request) {
        ConversationSession context = request.context();
        if (context == null) {
            return Locale.ENGLISH;
        }
        return context.language() == com.diegus.chatbotlallastra.domain.model.LanguageCode.ES
                ? Locale.forLanguageTag("es") : Locale.ENGLISH;
    }

    private boolean containsToken(String normalizedMessage, String value) {
        String normalizedValue = normalize(value);
        return normalizedMessage.equals(normalizedValue)
                || normalizedMessage.startsWith(normalizedValue + " ")
                || normalizedMessage.endsWith(" " + normalizedValue)
                || normalizedMessage.contains(" " + normalizedValue + " ");
    }

    private boolean looksLikeSpecificUnit(String normalizedMessage) {
        if (normalizedMessage.contains("reservar la ")
                || normalizedMessage.contains("reservar el ")
                || normalizedMessage.contains("reserve the ")
                || normalizedMessage.contains("book the ")) {
            return true;
        }
        if (SPECIFIC_UNIT_RESERVATION.matcher(normalizedMessage).find()) {
            return true;
        }
        var availabilityMatch = SPECIFIC_UNIT_AVAILABILITY.matcher(normalizedMessage);
        return availabilityMatch.find()
                && !GENERIC_ACCOMMODATION_TERMS.contains(availabilityMatch.group(1));
    }

    private String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    private record UnitProfile(
            String name,
            AccommodationId accommodation,
            boolean bookingEligible,
            boolean ducha,
        boolean directOnly,
            boolean notReservable) {
    }
}
