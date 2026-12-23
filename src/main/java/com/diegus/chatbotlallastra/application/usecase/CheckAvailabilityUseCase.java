package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.AvailabilityQuery;
import com.diegus.chatbotlallastra.domain.model.AvailabilityResult;
import com.diegus.chatbotlallastra.domain.model.AvailabilitySourceException;
import com.diegus.chatbotlallastra.domain.model.AvailableUnit;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityDiscrepancyPort;
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityPort;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class CheckAvailabilityUseCase {
    private final AvailabilityPort misterPlan;
    private final List<AvailabilityPort> bookingSources;
    private final String bookingProvider;
    private final ContactFallbackService fallbackService;
    private final AvailabilityDiscrepancyPort discrepancyPort;
    private final Duration totalDeadline;

    public CheckAvailabilityUseCase(
            AvailabilityPort misterPlan,
            List<AvailabilityPort> bookingSources,
            String bookingProvider,
            ContactFallbackService fallbackService,
            AvailabilityDiscrepancyPort discrepancyPort,
            Duration totalDeadline) {
        this.misterPlan = Objects.requireNonNull(misterPlan);
        this.bookingSources = List.copyOf(bookingSources);
        this.bookingProvider = bookingProvider == null ? "OFFICIAL" : bookingProvider.toUpperCase(Locale.ROOT);
        this.fallbackService = Objects.requireNonNull(fallbackService);
        this.discrepancyPort = Objects.requireNonNull(discrepancyPort);
        this.totalDeadline = Objects.requireNonNull(totalDeadline);
        if (totalDeadline.isZero() || totalDeadline.isNegative()) {
            throw new IllegalArgumentException("The availability deadline must be positive");
        }
    }

    public GuestReply checkAvailability(
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            AccommodationId accommodationType,
            List<Integer> childrenAges,
            Locale language) {
        Objects.requireNonNull(language, "language must not be null");
        if (checkIn == null || checkOut == null || adults == null || accommodationType == null) {
            return clarification(language, missingFields(checkIn, checkOut, adults, accommodationType));
        }
        if (checkIn.isBefore(LocalDate.now(Clock.systemUTC()))) {
            return clarification(language, "a check-in date that is not in the past");
        }

        AvailabilityQuery query;
        try {
            query = new AvailabilityQuery(checkIn, checkOut, adults, childrenAges, accommodationType);
        } catch (IllegalArgumentException exception) {
            return clarification(language, invalidField(exception));
        }

        FutureTask<GuestReply> task = new FutureTask<>(() -> checkCompleteQuery(query, language));
        Thread.startVirtualThread(task);
        try {
            return task.get(totalDeadline.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException exception) {
            task.cancel(true);
            return fallback(language);
        } catch (InterruptedException exception) {
            task.cancel(true);
            Thread.currentThread().interrupt();
            return fallback(language);
        } catch (java.util.concurrent.ExecutionException exception) {
            return fallback(language);
        }
    }

    private GuestReply checkCompleteQuery(AvailabilityQuery query, Locale language) {
        AvailabilityResult primary = null;
        boolean childrenAgesRequired = false;
        try {
            if (misterPlan.enabled()) {
                primary = misterPlan.checkAvailability(query);
                if (!isTrustworthy(primary, SourceType.MISTER_PLAN)) {
                    primary = null;
                }
            }
        } catch (AvailabilitySourceException exception) {
            childrenAgesRequired = exception.kind() == AvailabilitySourceException.Kind.MISSING_CHILDREN_AGES;
        } catch (RuntimeException ignored) {
            primary = null;
        }

        List<AvailabilityResult> supplementaryResults = new ArrayList<>();
        for (AvailabilityPort source : bookingSources) {
            if (!source.enabled() || !isSelectedBookingSource(source.source())) {
                continue;
            }
            try {
                AvailabilityResult result = source.checkAvailability(query);
                if (isTrustworthy(result, source.source())) {
                    supplementaryResults.add(result);
                }
            } catch (AvailabilitySourceException exception) {
                childrenAgesRequired |= exception.kind()
                        == AvailabilitySourceException.Kind.MISSING_CHILDREN_AGES;
            } catch (RuntimeException ignored) {
                // Supplementary-source failures never replace a valid Mister Plan result.
            }
        }

        if (childrenAgesRequired) {
            return clarification(language, List.of("the ages of any children"));
        }
        if (primary == null) {
            return fallback(language);
        }

        boolean authoritativeAvailability = primary.available();
        boolean conflict = supplementaryResults.stream()
                .anyMatch(result -> !result.available().equals(authoritativeAvailability));
        for (AvailabilityResult supplementary : supplementaryResults) {
            if (!supplementary.available().equals(authoritativeAvailability)) {
                discrepancyPort.recordDiscrepancy(
                        SourceType.MISTER_PLAN, authoritativeAvailability,
                        supplementary.source(), supplementary.available());
            }
        }
        return replyFromPrimary(primary, supplementaryResults, conflict, language);
    }

    private boolean isTrustworthy(AvailabilityResult result, SourceType expectedSource) {
        return result != null
                && result.source() == expectedSource
                && result.available() != null;
    }

    private boolean isSelectedBookingSource(SourceType source) {
        return switch (bookingProvider) {
            case "OFFICIAL" -> source == SourceType.BOOKING_OFFICIAL;
            case "APIFY" -> source == SourceType.BOOKING_APIFY;
            case "BOTH" -> source == SourceType.BOOKING_OFFICIAL || source == SourceType.BOOKING_APIFY;
            default -> false;
        };
    }

    private GuestReply replyFromPrimary(
            AvailabilityResult primary,
            List<AvailabilityResult> supplementary,
            boolean conflict,
            Locale language) {
        boolean spanish = isSpanish(language);
        StringBuilder answer = new StringBuilder();
        if (primary.available()) {
            answer.append(spanish
                    ? "Hay disponibilidad para esas fechas."
                    : "The accommodation is available for those dates.");
            List<String> unitNames = primary.units().stream().map(AvailableUnit::name).toList();
            if (!unitNames.isEmpty()) {
                answer.append(spanish ? " Unidades disponibles: " : " Available units: ")
                        .append(String.join(", ", unitNames))
                        .append('.');
            }
        } else {
            answer.append(spanish
                    ? "No hay disponibilidad para esas fechas."
                    : "The accommodation is not available for those dates.");
        }
        if (primary.confirmationRequired()) {
            answer.append(spanish
                    ? " El resultado es informativo y está sujeto a confirmación."
                    : " This result is informational and subject to confirmation.");
        }

        List<SourceAttribution> sources = new ArrayList<>();
        sources.add(attribution(SourceType.MISTER_PLAN));
        if (!conflict) {
            supplementary.stream().map(result -> attribution(result.source())).forEach(sources::add);
        }
        return new GuestReply(answer.toString(), sources, true, false, primary.confirmationRequired());
    }

    private SourceAttribution attribution(SourceType source) {
        return switch (source) {
            case MISTER_PLAN -> new SourceAttribution(source, "Mister Plan", null);
            case BOOKING_OFFICIAL -> new SourceAttribution(source, "Official Booking", null);
            case BOOKING_APIFY -> new SourceAttribution(source, "Booking", null);
            default -> throw new IllegalArgumentException("Unsupported availability source");
        };
    }

    private List<String> missingFields(
            LocalDate checkIn, LocalDate checkOut, Integer adults, AccommodationId accommodationType) {
        List<String> missing = new ArrayList<>();
        if (checkIn == null) {
            missing.add("check-in date");
        }
        if (checkOut == null) {
            missing.add("check-out date");
        }
        if (adults == null) {
            missing.add("number of adults");
        }
        if (accommodationType == null) {
            missing.add("accommodation");
        }
        return missing;
    }

    private String invalidField(IllegalArgumentException exception) {
        String message = exception.getMessage();
        if (message != null && message.contains("checkOut")) {
            return "a check-out date after check-in";
        }
        if (message != null && message.contains("adults")) {
            return "a positive number of adults";
        }
        if (message != null && message.contains("childrenAges")) {
            return "valid children’s ages";
        }
        return "valid stay details";
    }

    private GuestReply clarification(Locale language, List<String> missing) {
        boolean spanish = isSpanish(language);
        String details = String.join(", ", missing);
        String answer;
        if (missing.size() == 1 && missing.getFirst().equals("the ages of any children")) {
            answer = spanish
                    ? "Para consultar la disponibilidad, indícame las edades de los niños."
                    : "To check availability, please provide the ages of any children.";
        } else {
            answer = spanish
                    ? "Para consultar la disponibilidad, indícame " + details + "."
                    : "To check availability, please provide " + details + ".";
        }
        return new GuestReply(answer, List.of(), false, false);
    }

    private GuestReply clarification(Locale language, String issue) {
        return clarification(language, List.of(issue));
    }

    private GuestReply fallback(Locale language) {
        return new GuestReply(fallbackService.createFallbackMessage(language),
                List.of(new SourceAttribution(SourceType.FALLBACK, "Contact fallback", null)),
                false, true);
    }

    private boolean isSpanish(Locale language) {
        return "es".equalsIgnoreCase(language.getLanguage());
    }
}
