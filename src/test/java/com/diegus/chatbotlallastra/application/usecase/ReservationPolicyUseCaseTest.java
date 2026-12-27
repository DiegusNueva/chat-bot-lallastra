package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.BookingDestination;
import com.diegus.chatbotlallastra.domain.model.BookingRedirectionRequest;
import com.diegus.chatbotlallastra.domain.model.ReservationPolicyOutcome;
import com.diegus.chatbotlallastra.domain.model.ReservationPolicyRequest;
import com.diegus.chatbotlallastra.domain.port.out.BookingRedirectionPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReservationPolicyUseCaseTest {
    private BookingRedirectionPort redirection;
    private ReservationPolicyUseCase useCase;

    @BeforeEach
    void setUp() {
        redirection = mock(BookingRedirectionPort.class);
        when(redirection.resolve(any(BookingRedirectionRequest.class))).thenReturn(
                new BookingDestination(
                        BookingDestination.Kind.DEEP_LINK,
                        "https://booking.example/hotel",
                        BookingDestination.Reason.CONFIGURED));
        useCase = new ReservationPolicyUseCase(redirection);
    }

    @Test
    void resolvesBookingEligibleRoomsWithoutClaimingAvailability() {
        var result = useCase.evaluate(request("Quiero reservar la Azul por Booking", AccommodationId.HOTEL_RURAL))
                .orElseThrow();

        assertThat(result.outcome()).isEqualTo(ReservationPolicyOutcome.BOOKING_ELIGIBLE);
        assertThat(result.roomName()).isEqualTo("Azul");
        assertThat(result.destination().kind()).isEqualTo(BookingDestination.Kind.DEEP_LINK);
        assertThat(result.reasons()).contains("BOOKING_ELIGIBLE");
    }

    @Test
    void routesHidroToDirectContactAndTreatsRetiredUnitsAsUnknown() {
        var hidro = useCase.evaluate(request("¿Puedo reservar Hidro?", AccommodationId.HOTEL_RURAL))
                .orElseThrow();
        var rosa = useCase.evaluate(request("¿Cómo reservo la Rosa?", AccommodationId.HOTEL_RURAL))
                .orElseThrow();
        var golpeceri = useCase.evaluate(request("¿Está disponible Golpeceri?", AccommodationId.APARTAMENTOS))
                .orElseThrow();

        assertThat(hidro.outcome()).isEqualTo(ReservationPolicyOutcome.DIRECT_CONTACT);
        assertThat(rosa.outcome()).isEqualTo(ReservationPolicyOutcome.NEEDS_CLARIFICATION);
        assertThat(rosa.reasons()).contains("UNKNOWN_ROOM");
        assertThat(golpeceri.outcome()).isEqualTo(ReservationPolicyOutcome.NEEDS_CLARIFICATION);
        assertThat(golpeceri.reasons()).contains("UNKNOWN_ROOM");
    }

    @Test
    void preservesDuchaTripleRepresentationForThreeGuests() {
        var result = useCase.evaluate(request(
                "Quiero reservar Ducha para tres por Mister Plan", AccommodationId.HOTEL_RURAL))
                .orElseThrow();

        assertThat(result.outcome()).isEqualTo(ReservationPolicyOutcome.BOOKING_ELIGIBLE);
        assertThat(result.reasons()).contains("MISTER_PLAN_TRIPLE_EXTRA_BED");
    }

    @Test
    void clarifiesUnknownRoomsAndConflictingAccommodation() {
        var unknown = useCase.evaluate(request(
                "Quiero reservar la Turquesa", AccommodationId.HOTEL_RURAL)).orElseThrow();
        var conflict = useCase.evaluate(request(
                "Quiero reservar la Azul", AccommodationId.APARTAMENTOS)).orElseThrow();

        assertThat(unknown.outcome()).isEqualTo(ReservationPolicyOutcome.NEEDS_CLARIFICATION);
        assertThat(unknown.reasons()).contains("UNKNOWN_ROOM");
        assertThat(conflict.outcome()).isEqualTo(ReservationPolicyOutcome.NEEDS_CLARIFICATION);
        assertThat(conflict.reasons()).contains("ACCOMMODATION_CONFLICT");
    }

    @Test
    void ignoresNonReservationCatalogQuestions() {
        assertThat(useCase.evaluate(request("¿Cómo es la Azul?", AccommodationId.HOTEL_RURAL)))
                .isEmpty();
    }

    private ReservationPolicyRequest request(String message, AccommodationId accommodation) {
        return new ReservationPolicyRequest(null, message, accommodation, null);
    }
}
