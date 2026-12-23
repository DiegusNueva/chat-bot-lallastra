package com.diegus.chatbotlallastra.infrastructure.configuration;

import com.diegus.chatbotlallastra.domain.model.BookingDestination;
import com.diegus.chatbotlallastra.domain.model.BookingRedirectionRequest;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class BookingRedirectionConfigurationTest {
    @Test
    void prefersAValidDeepLinkOverTheWidget() {
        BookingRedirectionConfiguration configuration = new BookingRedirectionConfiguration(
                booking("https://booking.example/hotel", "https://booking.example/search",
                        "booking.example"));

        BookingDestination destination = configuration.resolve(
                new BookingRedirectionRequest("Azul", Locale.ENGLISH));

        assertThat(destination.kind()).isEqualTo(BookingDestination.Kind.DEEP_LINK);
        assertThat(destination.url()).isEqualTo("https://booking.example/hotel");
        assertThat(destination.reason()).isEqualTo(BookingDestination.Reason.CONFIGURED);
    }

    @Test
    void fallsBackToWidgetWhenTheDeepLinkIsInvalid() {
        BookingRedirectionConfiguration configuration = new BookingRedirectionConfiguration(
                booking("http://booking.example/hotel", "https://booking.example/search",
                        "booking.example"));

        BookingDestination destination = configuration.resolve(
                new BookingRedirectionRequest("Verde", Locale.ENGLISH));

        assertThat(destination.kind()).isEqualTo(BookingDestination.Kind.WIDGET);
        assertThat(destination.url()).isEqualTo("https://booking.example/search");
    }

    @Test
    void rejectsUnallowlistedAndUserControlledDestinations() {
        BookingRedirectionConfiguration configuration = new BookingRedirectionConfiguration(
                booking("javascript:alert(1)", "https://attacker.example/search",
                        "booking.example"));

        BookingDestination destination = configuration.resolve(
                new BookingRedirectionRequest("Azul https://attacker.example", Locale.ENGLISH));

        assertThat(destination.kind()).isEqualTo(BookingDestination.Kind.NONE);
        assertThat(destination.reason()).isEqualTo(BookingDestination.Reason.INVALID_URL);
        assertThat(destination.url()).isNull();
    }

    @Test
    void reportsMissingConfigurationWithoutThrowing() {
        BookingRedirectionConfiguration configuration = new BookingRedirectionConfiguration(
                booking("", "", ""));

        BookingDestination destination = configuration.resolve(
                new BookingRedirectionRequest("Ducha", Locale.ENGLISH));

        assertThat(destination).isEqualTo(
                BookingDestination.none(BookingDestination.Reason.MISSING));
    }

    private static AssistantProperties.Booking booking(
            String deepLink,
            String widget,
            String allowedHosts) {
        return new AssistantProperties.Booking(
                "", "", "", false, "OFFICIAL", deepLink, widget, allowedHosts);
    }
}
