package com.diegus.chatbotlallastra.infrastructure.configuration;

import com.diegus.chatbotlallastra.domain.model.BookingDestination;
import com.diegus.chatbotlallastra.domain.model.BookingRedirectionRequest;
import com.diegus.chatbotlallastra.domain.port.out.BookingRedirectionPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public final class BookingRedirectionConfiguration implements BookingRedirectionPort {
    private final String deepLink;
    private final String searchWidgetUrl;
    private final Set<String> allowedHosts;

    @Autowired
    public BookingRedirectionConfiguration(AssistantProperties properties) {
        this(Objects.requireNonNull(properties).integrations().booking());
    }

    public BookingRedirectionConfiguration(AssistantProperties.Booking booking) {
        Objects.requireNonNull(booking, "booking must not be null");
        deepLink = normalize(booking.deepLink());
        searchWidgetUrl = normalize(booking.searchWidgetUrl());
        allowedHosts = parseHosts(booking.allowedHosts());
    }

    @Override
    public BookingDestination resolve(BookingRedirectionRequest request) {
        if (request == null) {
            return BookingDestination.none(BookingDestination.Reason.MISSING);
        }
        boolean hasInvalidConfiguration = false;
        var validDeepLink = validate(deepLink);
        if (validDeepLink.isPresent()) {
            return new BookingDestination(
                    BookingDestination.Kind.DEEP_LINK,
                    validDeepLink.orElseThrow(),
                    BookingDestination.Reason.CONFIGURED);
        }
        hasInvalidConfiguration |= deepLink != null;

        var validWidget = validate(searchWidgetUrl);
        if (validWidget.isPresent()) {
            return new BookingDestination(
                    BookingDestination.Kind.WIDGET,
                    validWidget.orElseThrow(),
                    BookingDestination.Reason.CONFIGURED);
        }
        hasInvalidConfiguration |= searchWidgetUrl != null;

        return BookingDestination.none(hasInvalidConfiguration
                ? BookingDestination.Reason.INVALID_URL
                : BookingDestination.Reason.MISSING);
    }

    private java.util.Optional<String> validate(String configuredUrl) {
        if (configuredUrl == null) {
            return java.util.Optional.empty();
        }
        try {
            URI uri = URI.create(configuredUrl);
            String host = uri.getHost();
            if (!uri.isAbsolute()
                    || !"https".equalsIgnoreCase(uri.getScheme())
                    || host == null
                    || host.isBlank()
                    || uri.getUserInfo() != null
                    || !allowedHosts.contains(host.toLowerCase(Locale.ROOT))) {
                return java.util.Optional.empty();
            }
            return java.util.Optional.of(uri.toASCIIString());
        } catch (IllegalArgumentException exception) {
            return java.util.Optional.empty();
        }
    }

    private Set<String> parseHosts(String configuredHosts) {
        if (configuredHosts == null || configuredHosts.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(configuredHosts.split(","))
                .map(String::strip)
                .filter(host -> !host.isEmpty())
                .map(host -> host.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
