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

public final class PriceCalculationUseCase {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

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
        if (!isPriceQuestion(question) || accommodation == null || checkIn == null || checkOut == null
                || !checkOut.isAfter(checkIn) || language == null) {
            return Optional.empty();
        }

        List<Integer> safeChildrenAges = childrenAges == null ? List.of() : List.copyOf(childrenAges);
        List<PriceQuote> quotes = selectQuotes(question, accommodation, checkIn, checkOut, adults, safeChildrenAges);
        if (quotes.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(new GuestReply(
                renderAnswer(quotes, checkIn, checkOut, adults, safeChildrenAges, language),
                List.of(new SourceAttribution(
                        SourceType.PROPERTY_CATALOG,
                        isSpanish(language) ? "Catálogo de alojamientos" : "Accommodation catalog",
                        null)),
                true,
                false));
    }

    private List<PriceQuote> selectQuotes(
            String question,
            AccommodationId accommodation,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges) {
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
                            apartment, checkIn, checkOut, adults, childrenAges))
                    .flatMap(Optional::stream)
                    .forEach(quotes::add);
            return quotes;
        }
        if (!matchingRooms.isEmpty()) {
            matchingRooms.stream()
                    .map(room -> calculateRoom(room, checkIn, checkOut, adults, childrenAges))
                    .flatMap(Optional::stream)
                    .forEach(quotes::add);
            return quotes;
        }

        if (accommodation == AccommodationId.APARTAMENTOS) {
            apartments.stream()
                    .map(apartment -> calculateApartment(
                            apartment, checkIn, checkOut, adults, childrenAges))
                    .flatMap(Optional::stream)
                    .forEach(quotes::add);
        } else if (accommodation == AccommodationId.HOTEL_RURAL) {
            rooms.stream()
                    .map(room -> calculateRoom(room, checkIn, checkOut, adults, childrenAges))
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
            List<Integer> childrenAges) {
        Optional<BigDecimal> supplement = apartmentSupplement(apartment, adults, childrenAges);
        if (supplement.isEmpty()) {
            return Optional.empty();
        }
        List<DailyPrice> dailyPrices = new ArrayList<>();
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
            dailyPrices.add(new DailyPrice(season.orElseThrow(), rate.orElseThrow().nightlyPrice()));
        }
        return Optional.of(toQuote(apartment.name(), dailyPrices, supplement.orElseThrow()));
    }

    private Optional<PriceQuote> calculateRoom(
            CatalogRoom room,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adults,
            List<Integer> childrenAges) {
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
            if (guests > 2) {
                if (guests > 3 || !room.permitsExtraBed()) {
                    return Optional.empty();
                }
                supplement = rate.orElseThrow().extraBedSupplement();
            }
            dailyPrices.add(new DailyPrice(
                    season.orElseThrow(), rate.orElseThrow().basePrice(), supplement));
        }
        return Optional.of(toQuote(room.name(), dailyPrices));
    }

    private Optional<BigDecimal> apartmentSupplement(
            CatalogApartment apartment,
            Integer adults,
            List<Integer> childrenAges) {
        int guests = guestCount(adults, childrenAges);
        if (guests == 0) {
            return Optional.of(ZERO);
        }
        if (guests > apartment.capacity()) {
            return Optional.empty();
        }
        return Optional.of(guests >= 4 ? apartment.fourGuestSupplement() : ZERO);
    }

    private PriceQuote toQuote(String unitName, List<DailyPrice> dailyPrices, BigDecimal supplement) {
        List<DailyPrice> adjustedPrices = dailyPrices.stream()
                .map(price -> new DailyPrice(price.season(), price.basePrice(), supplement))
                .toList();
        return toQuote(unitName, adjustedPrices);
    }

    private PriceQuote toQuote(String unitName, List<DailyPrice> dailyPrices) {
        Map<CatalogSeason, SeasonTotals> bySeason = new LinkedHashMap<>();
        for (DailyPrice dailyPrice : dailyPrices) {
            SeasonTotals current = bySeason.computeIfAbsent(
                    dailyPrice.season(), ignored -> new SeasonTotals(0, ZERO, ZERO));
            bySeason.put(dailyPrice.season(), new SeasonTotals(
                    current.nights() + 1,
                    current.baseTotal().add(dailyPrice.basePrice()),
                    current.supplementTotal().add(dailyPrice.supplement())));
        }
        BigDecimal baseTotal = bySeason.values().stream()
                .map(SeasonTotals::baseTotal)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal supplementTotal = bySeason.values().stream()
                .map(SeasonTotals::supplementTotal)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal netTotal = money(baseTotal.add(supplementTotal));
        BigDecimal vat = money(netTotal.multiply(vatRate));
        return new PriceQuote(unitName, List.copyOf(bySeason.entrySet().stream()
                .map(entry -> new SeasonQuote(entry.getKey(), entry.getValue()))
                .toList()), money(baseTotal), money(supplementTotal), netTotal, vat, money(netTotal.add(vat)));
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
        StringBuilder answer = new StringBuilder(spanish
                ? "Cálculo orientativo para " + formatDate(checkIn) + " a " + formatDate(checkOut)
                + " (" + nights + " noches):"
                : "Estimated calculation for " + formatDate(checkIn) + " to " + formatDate(checkOut)
                + " (" + nights + " nights):");

        for (PriceQuote quote : quotes) {
            answer.append("\n\n").append(quote.unitName()).append(':');
            for (SeasonQuote season : quote.seasonQuotes()) {
                answer.append("\n- ").append(season.nights()).append(spanish ? " noches, temporada " : " nights, ")
                        .append(season.season()).append(": ")
                        .append(formatMoney(season.baseTotal(), language)).append(" €");
            }
            if (quote.supplementTotal().signum() > 0) {
                answer.append(spanish ? "\n- Suplemento de ocupación: " : "\n- Occupancy supplement: ")
                        .append(formatMoney(quote.supplementTotal(), language)).append(" €");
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
                "cost", "iva", "vat", "impuesto", "importe")
                .stream()
                .anyMatch(term -> containsToken(normalized, term));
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

    private BigDecimal money(BigDecimal amount) {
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

    private record DailyPrice(CatalogSeason season, BigDecimal basePrice, BigDecimal supplement) {
        private DailyPrice(CatalogSeason season, BigDecimal basePrice) {
            this(season, basePrice, ZERO);
        }
    }

    private record SeasonTotals(long nights, BigDecimal baseTotal, BigDecimal supplementTotal) {
    }

    private record SeasonQuote(CatalogSeason season, long nights, BigDecimal baseTotal) {
        private SeasonQuote(CatalogSeason season, SeasonTotals totals) {
            this(season, totals.nights(), totals.baseTotal());
        }
    }

    private record PriceQuote(
            String unitName,
            List<SeasonQuote> seasonQuotes,
            BigDecimal baseTotal,
            BigDecimal supplementTotal,
            BigDecimal netTotal,
            BigDecimal vat,
            BigDecimal grossTotal) {
    }
}
