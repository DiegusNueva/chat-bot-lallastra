package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.CatalogApartment;
import com.diegus.chatbotlallastra.domain.model.CatalogRoom;
import com.diegus.chatbotlallastra.domain.model.CatalogSeason;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.SeasonalApartmentRate;
import com.diegus.chatbotlallastra.domain.model.SeasonalRoomRate;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.PropertyCatalogPort;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PriceCalculationUseCase {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    private static final Pattern NIGHTS_PATTERN = Pattern.compile(
            "\\b(\\d{1,2})\\s+(?:noche|noches|night|nights)\\b");
    private static final Pattern POSITIVE_INTEGER_PATTERN = Pattern.compile("\\b(\\d+)\\b");

    private final PropertyCatalogPort propertyCatalog;
    private final BigDecimal vatRate;

    public PriceCalculationUseCase(PropertyCatalogPort propertyCatalog, BigDecimal vatRate) {
        this.propertyCatalog = Objects.requireNonNull(propertyCatalog, "propertyCatalog must not be null");
        this.vatRate = Objects.requireNonNull(vatRate, "vatRate must not be null");
        if (vatRate.signum() < 0) {
            throw new IllegalArgumentException("vatRate must not be negative");
        }
    }

    public Optional<GuestReply> answer(
            String question,
            AccommodationId accommodation,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges,
            Locale language) {
        return answer(question, accommodation, checkIn, checkOut, adults, childrenAges, null, language);
    }

    public Optional<GuestReply> answer(
            String question,
            AccommodationId accommodation,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges,
            Boolean extraBed,
            Locale language) {
        if ((!isPriceQuestion(question) && !isStayQuoteQuestion(question))
                || accommodation == null || language == null) {
            return Optional.empty();
        }

        List<Integer> safeChildrenAges = childrenAges == null ? List.of() : List.copyOf(childrenAges);
        boolean extraBedRequested = Boolean.TRUE.equals(extraBed) || containsExtraBed(question);
        boolean hasValidDates = checkIn != null && checkOut != null && checkOut.isAfter(checkIn);
        if (!hasValidDates) {
            OptionalInt nights = extractNights(question);
            if (nights.isEmpty()) {
                return Optional.empty();
            }
            Optional<CatalogSeason> requestedSeason = extractSeason(question);
            if (requestedSeason.isEmpty()) {
                return Optional.of(new GuestReply(
                        missingSeasonAnswer(nights.orElseThrow(), accommodation, language),
                        List.of(catalogSource(language)),
                        true,
                        false));
            }
            CatalogSeason season = requestedSeason.orElseThrow();
            List<PriceQuote> quotes = selectQuotesForSeason(
                    question, accommodation, nights.orElseThrow(), season,
                    adults, safeChildrenAges, extraBedRequested);
            if (quotes.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(new GuestReply(
                    renderSeasonAnswer(
                            quotes, nights.orElseThrow(), season, accommodation,
                            adults, safeChildrenAges, language),
                    List.of(catalogSource(language)),
                    true,
                    false));
        }

        List<PriceQuote> quotes = selectQuotes(
                question, accommodation, checkIn, checkOut, adults, safeChildrenAges, extraBedRequested);
        if (quotes.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(new GuestReply(
                renderAnswer(quotes, checkIn, checkOut, adults, safeChildrenAges, language),
                List.of(catalogSource(language)),
                true,
                false));
    }

    private List<PriceQuote> selectQuotes(
            String question,
            AccommodationId accommodation,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges,
            boolean extraBedRequested) {
        List<CatalogApartment> apartments = propertyCatalog.findApartments(AccommodationId.APARTAMENTOS);
        List<CatalogRoom> rooms = propertyCatalog.findRooms(AccommodationId.HOTEL_RURAL);
        String normalizedQuestion = normalize(question);

        List<CatalogApartment> matchingApartments = apartments.stream()
                .filter(apartment -> containsToken(normalizedQuestion, normalize(apartment.name())))
                .toList();
        List<CatalogRoom> matchingRooms = rooms.stream()
                .filter(room -> containsToken(normalizedQuestion, normalize(room.name())))
                .toList();

        List<PriceQuote> quotes = new ArrayList<>();
        if (!matchingApartments.isEmpty()) {
            matchingApartments.stream()
                    .map(apartment -> calculateApartment(
                            apartment, checkIn, checkOut, adults, childrenAges, extraBedRequested))
                    .flatMap(Optional::stream)
                    .forEach(quotes::add);
            return quotes;
        }
        if (!matchingRooms.isEmpty()) {
            matchingRooms.stream()
                    .map(room -> calculateRoom(
                            room, checkIn, checkOut, adults, childrenAges, extraBedRequested))
                    .flatMap(Optional::stream)
                    .forEach(quotes::add);
            return quotes;
        }

        if (accommodation == AccommodationId.APARTAMENTOS) {
            apartments.stream()
                    .map(apartment -> calculateApartment(
                            apartment, checkIn, checkOut, adults, childrenAges, extraBedRequested))
                    .flatMap(Optional::stream)
                    .forEach(quotes::add);
        } else if (accommodation == AccommodationId.HOTEL_RURAL) {
            rooms.stream()
                    .map(room -> calculateRoom(
                            room, checkIn, checkOut, adults, childrenAges, extraBedRequested))
                    .flatMap(Optional::stream)
                    .forEach(quotes::add);
        }
        return quotes;
    }

    private List<PriceQuote> selectQuotesForSeason(
            String question,
            AccommodationId accommodation,
            int nights,
            CatalogSeason season,
            Integer adults,
            List<Integer> childrenAges,
            boolean extraBedRequested) {
        List<CatalogApartment> apartments = propertyCatalog.findApartments(AccommodationId.APARTAMENTOS);
        List<CatalogRoom> rooms = propertyCatalog.findRooms(AccommodationId.HOTEL_RURAL);
        String normalizedQuestion = normalize(question);

        List<CatalogApartment> matchingApartments = apartments.stream()
                .filter(apartment -> containsToken(normalizedQuestion, normalize(apartment.name())))
                .toList();
        List<CatalogRoom> matchingRooms = rooms.stream()
                .filter(room -> containsToken(normalizedQuestion, normalize(room.name())))
                .toList();

        List<PriceQuote> quotes = new ArrayList<>();
        if (!matchingApartments.isEmpty()) {
            matchingApartments.stream()
                    .map(apartment -> calculateApartmentForSeason(
                            apartment, nights, season, adults, childrenAges, extraBedRequested))
                    .flatMap(Optional::stream)
                    .forEach(quotes::add);
            return quotes;
        }
        if (!matchingRooms.isEmpty()) {
            matchingRooms.stream()
                    .map(room -> calculateRoomForSeason(
                            room, nights, season, adults, childrenAges, extraBedRequested))
                    .flatMap(Optional::stream)
                    .forEach(quotes::add);
            return quotes;
        }

        if (accommodation == AccommodationId.APARTAMENTOS) {
            apartments.stream()
                    .map(apartment -> calculateApartmentForSeason(
                            apartment, nights, season, adults, childrenAges, extraBedRequested))
                    .flatMap(Optional::stream)
                    .forEach(quotes::add);
        } else if (accommodation == AccommodationId.HOTEL_RURAL) {
            rooms.stream()
                    .map(room -> calculateRoomForSeason(
                            room, nights, season, adults, childrenAges, extraBedRequested))
                    .flatMap(Optional::stream)
                    .forEach(quotes::add);
        }
        return quotes;
    }

    private Optional<PriceQuote> calculateApartment(
            CatalogApartment apartment,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges,
            boolean extraBedRequested) {
        if (!isValidApartmentOccupancy(apartment, adults, childrenAges, extraBedRequested)) {
            return Optional.empty();
        }
        List<DailyPrice> dailyPrices = new ArrayList<>();
        int guests = guestCount(adults, childrenAges);
        BigDecimal occupancySupplement = guests >= 4
                ? apartment.fourGuestSupplement() : ZERO;
        for (LocalDate date = checkIn; date.isBefore(checkOut); date = date.plusDays(1)) {
            Optional<CatalogSeason> season = propertyCatalog.findSeason(date);
            if (season.isEmpty()) {
                return Optional.empty();
            }
            Optional<SeasonalApartmentRate> rate = apartment.rates().stream()
                    .filter(candidate -> candidate.season() == season.orElseThrow())
                    .findFirst();
            if (rate.isEmpty()) {
                return Optional.empty();
            }
            SeasonalApartmentRate seasonalRate = rate.orElseThrow();
            dailyPrices.add(new DailyPrice(
                    season.orElseThrow(),
                    seasonalRate.nightlyPrice(),
                    occupancySupplement,
                    extraBedRequested ? seasonalRate.extraBedSupplement() : ZERO));
        }
        return Optional.of(toQuote(apartment.name(), dailyPrices));
    }

    private Optional<PriceQuote> calculateApartmentForSeason(
            CatalogApartment apartment,
            int nights,
            CatalogSeason season,
            Integer adults,
            List<Integer> childrenAges,
            boolean extraBedRequested) {
        if (!isValidApartmentOccupancy(apartment, adults, childrenAges, extraBedRequested)) {
            return Optional.empty();
        }
        Optional<SeasonalApartmentRate> rate = apartment.rates().stream()
                .filter(candidate -> candidate.season() == season)
                .findFirst();
        if (rate.isEmpty()) {
            return Optional.empty();
        }

        int guests = guestCount(adults, childrenAges);
        BigDecimal occupancySupplement = guests >= 4
                ? apartment.fourGuestSupplement() : ZERO;
        SeasonalApartmentRate seasonalRate = rate.orElseThrow();
        List<DailyPrice> dailyPrices = new ArrayList<>(nights);
        for (int night = 0; night < nights; night++) {
            dailyPrices.add(new DailyPrice(
                    season,
                    seasonalRate.nightlyPrice(),
                    occupancySupplement,
                    extraBedRequested ? seasonalRate.extraBedSupplement() : ZERO));
        }
        return Optional.of(toQuote(apartment.name(), dailyPrices));
    }

    private Optional<PriceQuote> calculateRoom(
            CatalogRoom room,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges,
            boolean extraBedRequested) {
        List<DailyPrice> dailyPrices = new ArrayList<>();
        int guests = guestCount(adults, childrenAges);
        for (LocalDate date = checkIn; date.isBefore(checkOut); date = date.plusDays(1)) {
            Optional<CatalogSeason> season = propertyCatalog.findSeason(date);
            if (season.isEmpty()) {
                return Optional.empty();
            }
            Optional<SeasonalRoomRate> rate = room.rates().stream()
                    .filter(candidate -> candidate.season() == season.orElseThrow())
                    .findFirst();
            if (rate.isEmpty()) {
                return Optional.empty();
            }
            BigDecimal supplement = ZERO;
            if (extraBedRequested || guests > 2) {
                if (guests > 3 || !room.permitsExtraBed()) {
                    return Optional.empty();
                }
                supplement = rate.orElseThrow().extraBedSupplement();
            }
            dailyPrices.add(new DailyPrice(
                    season.orElseThrow(), rate.orElseThrow().basePrice(), ZERO, supplement));
        }
        return Optional.of(toQuote(room.name(), dailyPrices));
    }

    private Optional<PriceQuote> calculateRoomForSeason(
            CatalogRoom room,
            int nights,
            CatalogSeason season,
            Integer adults,
            List<Integer> childrenAges,
            boolean extraBedRequested) {
        Optional<SeasonalRoomRate> rate = room.rates().stream()
                .filter(candidate -> candidate.season() == season)
                .findFirst();
        if (rate.isEmpty()) {
            return Optional.empty();
        }

        int guests = guestCount(adults, childrenAges);
        BigDecimal supplement = ZERO;
        if (extraBedRequested || guests > 2) {
            if (guests > 3 || !room.permitsExtraBed()) {
                return Optional.empty();
            }
            supplement = rate.orElseThrow().extraBedSupplement();
        }

        SeasonalRoomRate seasonalRate = rate.orElseThrow();
        List<DailyPrice> dailyPrices = new ArrayList<>(nights);
        for (int night = 0; night < nights; night++) {
            dailyPrices.add(new DailyPrice(
                    season,
                    seasonalRate.basePrice(),
                    ZERO,
                    supplement));
        }
        return Optional.of(toQuote(room.name(), dailyPrices));
    }

    private boolean isValidApartmentOccupancy(
            CatalogApartment apartment,
            Integer adults,
            List<Integer> childrenAges,
            boolean extraBedRequested) {
        int guests = guestCount(adults, childrenAges);
        if (guests > apartment.capacity()) {
            return false;
        }
        return !extraBedRequested
                || (apartment.permitsExtraBed() && guests + 1 <= apartment.capacity());
    }

    private PriceQuote toQuote(String unitName, List<DailyPrice> dailyPrices) {
        Map<CatalogSeason, SeasonTotals> bySeason = new LinkedHashMap<>();
        for (DailyPrice dailyPrice : dailyPrices) {
            SeasonTotals current = bySeason.computeIfAbsent(
                    dailyPrice.season(), ignored -> new SeasonTotals(0, ZERO, ZERO, ZERO));
            bySeason.put(dailyPrice.season(), new SeasonTotals(
                    current.nights() + 1,
                    current.baseTotal().add(dailyPrice.basePrice()),
                    current.occupancySupplementTotal().add(dailyPrice.occupancySupplement()),
                    current.extraBedSupplementTotal().add(dailyPrice.extraBedSupplement())));
        }
        BigDecimal baseTotal = bySeason.values().stream()
                .map(SeasonTotals::baseTotal)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal occupancySupplementTotal = bySeason.values().stream()
                .map(SeasonTotals::occupancySupplementTotal)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal extraBedSupplementTotal = bySeason.values().stream()
                .map(SeasonTotals::extraBedSupplementTotal)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal supplementTotal = occupancySupplementTotal.add(extraBedSupplementTotal);
        BigDecimal netTotal = money(baseTotal.add(supplementTotal));
        BigDecimal vat = money(netTotal.multiply(vatRate));
        return new PriceQuote(unitName, List.copyOf(bySeason.entrySet().stream()
                .map(entry -> new SeasonQuote(entry.getKey(), entry.getValue()))
                .toList()), money(baseTotal), money(occupancySupplementTotal),
                money(extraBedSupplementTotal), netTotal, vat, money(netTotal.add(vat)));
    }

    private String renderAnswer(
            List<PriceQuote> quotes,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges,
            Locale language) {
        boolean spanish = isSpanish(language);
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        String heading = spanish
                ? "Cálculo orientativo para " + formatDate(checkIn) + " a " + formatDate(checkOut)
                + " (" + nights + " noches):"
                : "Estimated calculation for " + formatDate(checkIn) + " to " + formatDate(checkOut)
                + " (" + nights + " nights):";
        return renderQuoteDetails(quotes, heading, adults, childrenAges, language);
    }

    private String renderSeasonAnswer(
            List<PriceQuote> quotes,
            int nights,
            CatalogSeason season,
            AccommodationId accommodation,
            Integer adults,
            List<Integer> childrenAges,
            Locale language) {
        boolean spanish = isSpanish(language);
        String heading = spanish
                ? "Cálculo orientativo para " + nights + " noches, temporada " + season + ":"
                : "Estimated calculation for " + nights + " nights, " + season + " season:";
        String answer = renderQuoteDetails(quotes, heading, adults, childrenAges, language);
        OptionalInt minimumStay = minimumHighSeasonStay(accommodation);
        if (season == CatalogSeason.ALTA
                && minimumStay.isPresent()
                && nights < minimumStay.orElseThrow()) {
            answer += spanish
                    ? "\n\nAviso: " + minimumStay.orElseThrow()
                    + " noches es la estancia mínima en temporada alta; este importe es orientativo "
                    + "y una estancia de " + nights + " noches no cumpliría esa condición."
                    : "\n\nNotice: " + minimumStay.orElseThrow()
                    + " nights is the minimum stay in high season; this amount is indicative and a "
                    + nights + "-night stay would not meet that condition.";
        }
        return answer;
    }

    private String renderQuoteDetails(
            List<PriceQuote> quotes,
            String heading,
            Integer adults,
            List<Integer> childrenAges,
            Locale language) {
        boolean spanish = isSpanish(language);
        StringBuilder answer = new StringBuilder(heading);
        for (PriceQuote quote : quotes) {
            answer.append("\n\n").append(quote.unitName()).append(':');
            for (SeasonQuote season : quote.seasonQuotes()) {
                answer.append("\n- ").append(season.nights()).append(spanish ? " noches, temporada " : " nights, ")
                        .append(season.season()).append(": ")
                        .append(formatMoney(season.nightlyBasePrice(), language))
                        .append(spanish ? " €/noche = " : " €/night = ")
                        .append(formatMoney(season.baseTotal(), language)).append(" €");
                if (season.occupancySupplementTotal().signum() > 0) {
                    answer.append(spanish
                                    ? "\n- Suplemento por cuatro huéspedes: "
                                    : "\n- Four-guest supplement: ")
                            .append(formatMoney(season.nightlyOccupancySupplement(), language))
                            .append(spanish ? " €/noche = " : " €/night = ")
                            .append(formatMoney(season.occupancySupplementTotal(), language)).append(" €");
                }
                if (season.extraBedSupplementTotal().signum() > 0) {
                    answer.append(spanish
                                    ? "\n- Suplemento de cama supletoria: "
                                    : "\n- Extra-bed supplement: ")
                            .append(formatMoney(season.nightlyExtraBedSupplement(), language))
                            .append(spanish ? " €/noche = " : " €/night = ")
                            .append(formatMoney(season.extraBedSupplementTotal(), language)).append(" €");
                }
            }
            answer.append(spanish ? "\n- Total sin IVA: " : "\n- Total before VAT: ")
                    .append(formatMoney(quote.netTotal(), language)).append(" €")
                    .append(spanish ? "\n- IVA (" : "\n- VAT (")
                    .append(formatPercent(language)).append("%): ")
                    .append(formatMoney(quote.vat(), language)).append(" €")
                    .append(spanish ? "\n- Precio final con IVA: " : "\n- Final price including VAT: ")
                    .append(formatMoney(quote.grossTotal(), language)).append(" €");
        }

        if (adults == null && childrenAges.isEmpty()) {
            answer.append(spanish
                    ? "\n\nNo se ha aplicado ningún suplemento de ocupación porque no se indicó el número de huéspedes."
                    : "\n\nNo occupancy supplement was applied because the number of guests was not provided.");
        }
        answer.append(spanish
                ? "\n\nLa tarifa procede del catálogo y no confirma la disponibilidad de la reserva."
                : "\n\nThe rate comes from the catalog and does not confirm reservation availability.");
        return answer.toString();
    }

    private String missingSeasonAnswer(int nights, AccommodationId accommodation, Locale language) {
        boolean spanish = isSpanish(language);
        String answer = spanish
                ? "Para calcular el precio final de " + nights
                + " noches necesito las fechas de entrada y salida o que me indiques la temporada "
                + "(alta, media, baja o especial). Las tarifas de "
                + accommodationLabel(accommodation, language) + " varían según la temporada."
                : "To calculate the final price for " + nights
                + " nights, I need the check-in and check-out dates or the season "
                + "(high, mid, low, or special). The rates for the "
                + accommodationLabel(accommodation, language) + " vary by season.";
        OptionalInt minimumStay = minimumHighSeasonStay(accommodation);
        if (minimumStay.isPresent()) {
            answer += spanish
                    ? " En temporada alta, la estancia mínima es de "
                    + minimumStay.orElseThrow() + " noches."
                    : " In high season, the minimum stay is "
                    + minimumStay.orElseThrow() + " nights.";
        }
        return answer;
    }

    private OptionalInt minimumHighSeasonStay(AccommodationId accommodation) {
        var catalog = propertyCatalog.findGuestInformation(accommodation);
        if (catalog == null || catalog.isEmpty()) {
            return OptionalInt.empty();
        }
        for (var fact : catalog.orElseThrow().facts()) {
            if (!"minimum_stay_high_season".equals(fact.key())) {
                continue;
            }
            Matcher matcher = POSITIVE_INTEGER_PATTERN.matcher(fact.content(Locale.ENGLISH));
            if (matcher.find()) {
                return OptionalInt.of(Integer.parseInt(matcher.group(1)));
            }
        }
        return OptionalInt.empty();
    }

    private SourceAttribution catalogSource(Locale language) {
        return new SourceAttribution(
                SourceType.PROPERTY_CATALOG,
                isSpanish(language) ? "Catálogo de alojamientos" : "Accommodation catalog",
                null);
    }

    private OptionalInt extractNights(String question) {
        if (question == null || question.isBlank()) {
            return OptionalInt.empty();
        }
        Matcher matcher = NIGHTS_PATTERN.matcher(normalize(question));
        if (!matcher.find()) {
            return OptionalInt.empty();
        }
        int nights = Integer.parseInt(matcher.group(1));
        return nights > 0 ? OptionalInt.of(nights) : OptionalInt.empty();
    }

    private Optional<CatalogSeason> extractSeason(String question) {
        if (question == null || question.isBlank()) {
            return Optional.empty();
        }
        String normalized = normalize(question);
        if (containsToken(normalized, "temporada alta")
                || containsToken(normalized, "high season")
                || containsToken(normalized, "alta")) {
            return Optional.of(CatalogSeason.ALTA);
        }
        if (containsToken(normalized, "temporada media")
                || containsToken(normalized, "mid season")
                || containsToken(normalized, "medium season")
                || containsToken(normalized, "media")) {
            return Optional.of(CatalogSeason.MEDIA);
        }
        if (containsToken(normalized, "temporada baja")
                || containsToken(normalized, "low season")
                || containsToken(normalized, "baja")) {
            return Optional.of(CatalogSeason.BAJA);
        }
        if (containsToken(normalized, "temporada especial")
                || containsToken(normalized, "special season")
                || containsToken(normalized, "especial")) {
            return Optional.of(CatalogSeason.ESPECIAL);
        }
        return Optional.empty();
    }

    private String accommodationLabel(AccommodationId accommodation, Locale language) {
        if (isSpanish(language)) {
            return accommodation == AccommodationId.HOTEL_RURAL ? "la habitación solicitada" : "el apartamento";
        }
        return accommodation == AccommodationId.HOTEL_RURAL ? "the requested room" : "the apartment";
    }

    private int guestCount(Integer adults, List<Integer> childrenAges) {
        return (adults == null ? 0 : adults) + childrenAges.size();
    }

    private boolean isPriceQuestion(String question) {
        if (question == null || question.isBlank()) {
            return false;
        }
        String normalized = normalize(question);
        return List.of(
                "precio", "precios", "tarifa", "tarifas", "coste", "costes",
                "cuanto cuesta", "cuanto cuestan", "price", "prices", "rate", "rates",
                "cuanto me cuesta", "cuanto me cuestan", "how much", "cost", "iva",
                "vat", "impuesto", "importe", "importe total", "precio final", "total")
                .stream()
                .anyMatch(term -> containsToken(normalized, term));
    }

    private boolean isStayQuoteQuestion(String question) {
        if (question == null || question.isBlank()) {
            return false;
        }
        String normalized = normalize(question);
        if (isMinimumStayQuestion(normalized)) {
            return false;
        }
        return (normalized.contains("ir a ")
                || normalized.contains("queremos ")
                || normalized.contains("vamos ")
                || normalized.contains("estancia")
                || normalized.contains("stay")
                || normalized.contains("go to ")
                || containsExtraBed(normalized))
                && (normalized.matches(".*\\b\\d{1,2}\\b.*")
                || normalized.matches(".*\\b\\d{1,2}\\s+(?:noche|noches|night|nights)\\b.*")
                || normalized.contains("fecha")
                || normalized.contains("date"));
    }

    private boolean isMinimumStayQuestion(String normalized) {
        return normalized.contains("estancia minima")
                || normalized.contains("minimum stay");
    }

    private boolean containsExtraBed(String question) {
        if (question == null || question.isBlank()) {
            return false;
        }
        String normalized = normalize(question);
        return normalized.contains("cama supletoria")
                || normalized.contains("cama extra")
                || normalized.contains("cama adicional")
                || normalized.contains("supletoria")
                || normalized.contains("extra bed")
                || normalized.contains("additional bed")
                || normalized.contains("rollaway bed");
    }

    private String formatDate(LocalDate date) {
        return DATE_FORMAT.format(date);
    }

    private String formatMoney(BigDecimal amount, Locale language) {
        return String.format(languageForFormatting(language), "%,.2f", amount);
    }

    private String formatPercent(Locale language) {
        return String.format(languageForFormatting(language), "%,.2f", vatRate.multiply(BigDecimal.valueOf(100)))
                .replace(",00", "");
    }

    private Locale languageForFormatting(Locale language) {
        return isSpanish(language) ? Locale.forLanguageTag("es-ES") : Locale.US;
    }

    private static BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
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

    private record DailyPrice(
            CatalogSeason season,
            BigDecimal basePrice,
            BigDecimal occupancySupplement,
            BigDecimal extraBedSupplement) {
    }

    private record SeasonTotals(
            long nights,
            BigDecimal baseTotal,
            BigDecimal occupancySupplementTotal,
            BigDecimal extraBedSupplementTotal) {
    }

    private record SeasonQuote(
            CatalogSeason season,
            long nights,
            BigDecimal baseTotal,
            BigDecimal occupancySupplementTotal,
            BigDecimal extraBedSupplementTotal,
            BigDecimal nightlyBasePrice,
            BigDecimal nightlyOccupancySupplement,
            BigDecimal nightlyExtraBedSupplement) {
        private SeasonQuote(CatalogSeason season, SeasonTotals totals) {
            this(
                    season,
                    totals.nights(),
                    money(totals.baseTotal()),
                    money(totals.occupancySupplementTotal()),
                    money(totals.extraBedSupplementTotal()),
                    averagePerNight(totals.baseTotal(), totals.nights()),
                    averagePerNight(totals.occupancySupplementTotal(), totals.nights()),
                    averagePerNight(totals.extraBedSupplementTotal(), totals.nights()));
        }

        private static BigDecimal averagePerNight(BigDecimal total, long nights) {
            return total.divide(BigDecimal.valueOf(nights), 2, RoundingMode.HALF_UP);
        }
    }

    private record PriceQuote(
            String unitName,
            List<SeasonQuote> seasonQuotes,
            BigDecimal baseTotal,
            BigDecimal occupancySupplementTotal,
            BigDecimal extraBedSupplementTotal,
            BigDecimal netTotal,
            BigDecimal vat,
            BigDecimal grossTotal) {
    }
}
