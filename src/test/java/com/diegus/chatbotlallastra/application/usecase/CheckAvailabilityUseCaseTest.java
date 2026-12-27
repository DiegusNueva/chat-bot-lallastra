package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.AvailabilityResult;
import com.diegus.chatbotlallastra.domain.model.AvailabilitySourceException;
import com.diegus.chatbotlallastra.domain.model.ContactChannel;
import com.diegus.chatbotlallastra.domain.model.ContactOption;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityDiscrepancyPort;
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CheckAvailabilityUseCaseTest {
    private AvailabilityPort misterPlan;
    private AvailabilityPort booking;
    private AvailabilityDiscrepancyPort discrepancyPort;
    private CheckAvailabilityUseCase useCase;

    @BeforeEach
    void setUp() {
        misterPlan = mock(AvailabilityPort.class);
        booking = mock(AvailabilityPort.class);
        discrepancyPort = mock(AvailabilityDiscrepancyPort.class);
        when(misterPlan.source()).thenReturn(SourceType.MISTER_PLAN);
        when(misterPlan.enabled()).thenReturn(true);
        when(booking.source()).thenReturn(SourceType.BOOKING_OFFICIAL);
        when(booking.enabled()).thenReturn(true);
        useCase = new CheckAvailabilityUseCase(
                misterPlan, List.of(booking), "OFFICIAL",
                new ContactFallbackService(() -> List.of()), discrepancyPort, Duration.ofSeconds(2));
    }

    @Test
    void asksForMissingOrInvalidDetailsWithoutCallingAnyAvailabilitySource() {
        GuestReply missing = useCase.checkAvailability(null, null, null, null, null, Locale.ENGLISH);
        GuestReply invalidDates = useCase.checkAvailability(
                LocalDate.parse("2027-06-12"), LocalDate.parse("2027-06-11"), 2,
                AccommodationId.HOTEL_RURAL, null, Locale.ENGLISH);
        GuestReply invalidAdults = useCase.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 0,
                AccommodationId.HOTEL_RURAL, null, Locale.ENGLISH);
        GuestReply pastDates = useCase.checkAvailability(
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(1), 2,
                AccommodationId.HOTEL_RURAL, List.of(), Locale.ENGLISH);

        assertThat(missing.answer()).containsIgnoringCase("check-in");
        assertThat(invalidDates.answer()).containsIgnoringCase("check-out");
        assertThat(invalidAdults.answer()).containsIgnoringCase("adult");
        assertThat(pastDates.answer()).containsIgnoringCase("not in the past");
        assertThat(List.of(missing, invalidDates, invalidAdults, pastDates))
                .allSatisfy(reply -> assertThat(reply.fallback()).isFalse());
        verify(misterPlan, never()).checkAvailability(any());
        verify(booking, never()).checkAvailability(any());
    }

    @Test
    void validMisterPlanResultSurvivesDisabledOrFailedBookingAndRequiresConfirmation() {
        when(booking.enabled()).thenReturn(false);
        when(misterPlan.checkAvailability(any())).thenReturn(result(SourceType.MISTER_PLAN, true, true));

        GuestReply reply = useCase.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.HOTEL_RURAL, List.of(), Locale.ENGLISH);

        assertThat(reply.answer()).containsIgnoringCase("available")
                .containsIgnoringCase("confirmation");
        assertThat(reply.grounded()).isTrue();
        assertThat(reply.fallback()).isFalse();
        assertThat(reply.confirmationRequired()).isTrue();
        assertThat(reply.sources()).extracting(source -> source.type()).containsExactly(SourceType.MISTER_PLAN);
        verify(booking, never()).checkAvailability(any());

        when(booking.enabled()).thenReturn(true);
        when(booking.checkAvailability(any())).thenThrow(AvailabilitySourceException.failure());
        GuestReply bookingFailed = useCase.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.HOTEL_RURAL, List.of(), Locale.ENGLISH);
        assertThat(bookingFailed.grounded()).isTrue();
        assertThat(bookingFailed.fallback()).isFalse();
        assertThat(bookingFailed.sources()).extracting(source -> source.type())
                .containsExactly(SourceType.MISTER_PLAN);
    }

    @Test
    void misterPlanFailureOrTimeoutNeverLetsSuccessfulBookingBecomeConfirmed() {
        when(misterPlan.checkAvailability(any())).thenThrow(AvailabilitySourceException.timeout());
        when(booking.checkAvailability(any())).thenReturn(result(SourceType.BOOKING_OFFICIAL, true, false));

        GuestReply reply = useCase.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.APARTAMENTOS, null, Locale.ENGLISH);

        assertThat(reply.answer()).containsIgnoringCase("cannot confirm")
                .containsIgnoringCase("contact");
        assertThat(reply.grounded()).isFalse();
        assertThat(reply.fallback()).isTrue();
        assertThat(reply.confirmationRequired()).isFalse();
        assertThat(reply.sources()).extracting(source -> source.type()).containsExactly(SourceType.FALLBACK);
        verify(booking).checkAvailability(any());

        ContactFallbackService configuredContacts = new ContactFallbackService(() -> List.of(
                new ContactOption(ContactChannel.PHONE, "+10000000001"),
                new ContactOption(ContactChannel.WHATSAPP, "+10000000002"),
                new ContactOption(ContactChannel.EMAIL, "guest@example.test")));
        CheckAvailabilityUseCase withContacts = new CheckAvailabilityUseCase(
                misterPlan, List.of(booking), "OFFICIAL", configuredContacts,
                discrepancyPort, Duration.ofSeconds(2));
        GuestReply orderedFallback = withContacts.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.APARTAMENTOS, null, Locale.ENGLISH);
        assertThat(orderedFallback.answer()).containsSubsequence("phone:", "WhatsApp:", "email:");
        assertThat(orderedFallback.answer()).doesNotContainIgnoringCase("available for those dates");
    }

    @Test
    void logsOnlySourceStatusesWhenOperationalSourcesConflictAndReturnsMisterPlan() {
        when(misterPlan.checkAvailability(any())).thenReturn(result(SourceType.MISTER_PLAN, false, true));
        when(booking.checkAvailability(any())).thenReturn(result(SourceType.BOOKING_OFFICIAL, true, false));

        GuestReply reply = useCase.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.APARTAMENTOS, List.of(), Locale.ENGLISH);

        assertThat(reply.answer()).containsIgnoringCase("not available");
        assertThat(reply.answer()).doesNotContainIgnoringCase("conflict", "contradiction", "booking");
        assertThat(reply.sources()).extracting(source -> source.type()).containsExactly(SourceType.MISTER_PLAN);
        verify(discrepancyPort).recordDiscrepancy(
                SourceType.MISTER_PLAN, false, SourceType.BOOKING_OFFICIAL, true);
    }

    @Test
    void contradictoryOfficialAndApifyResultsAreBothLoggedButOnlyMisterPlanIsAttributed() {
        AvailabilityPort apify = mock(AvailabilityPort.class);
        when(apify.source()).thenReturn(SourceType.BOOKING_APIFY);
        when(apify.enabled()).thenReturn(true);
        when(misterPlan.checkAvailability(any())).thenReturn(result(SourceType.MISTER_PLAN, true, true));
        when(booking.checkAvailability(any())).thenReturn(result(SourceType.BOOKING_OFFICIAL, false, false));
        when(apify.checkAvailability(any())).thenReturn(result(SourceType.BOOKING_APIFY, false, false));
        CheckAvailabilityUseCase bothSources = new CheckAvailabilityUseCase(
                misterPlan, List.of(booking, apify), "BOTH",
                new ContactFallbackService(() -> List.of()), discrepancyPort, Duration.ofSeconds(2));

        GuestReply reply = bothSources.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.APARTAMENTOS, List.of(), Locale.ENGLISH);

        assertThat(reply.answer()).containsIgnoringCase("available")
                .doesNotContainIgnoringCase("conflict", "contradiction", "booking", "apify");
        assertThat(reply.sources()).extracting(source -> source.type()).containsExactly(SourceType.MISTER_PLAN);
        verify(discrepancyPort).recordDiscrepancy(
                SourceType.MISTER_PLAN, true, SourceType.BOOKING_OFFICIAL, false);
        verify(discrepancyPort).recordDiscrepancy(
                SourceType.MISTER_PLAN, true, SourceType.BOOKING_APIFY, false);
    }

    @Test
    void misterPlanTimeoutNeverUsesApifyAsConfirmedAvailability() {
        AvailabilityPort apify = mock(AvailabilityPort.class);
        when(apify.source()).thenReturn(SourceType.BOOKING_APIFY);
        when(apify.enabled()).thenReturn(true);
        when(misterPlan.checkAvailability(any())).thenThrow(AvailabilitySourceException.timeout());
        when(booking.enabled()).thenReturn(false);
        when(apify.checkAvailability(any())).thenReturn(result(SourceType.BOOKING_APIFY, true, false));
        CheckAvailabilityUseCase apifyUseCase = new CheckAvailabilityUseCase(
                misterPlan, List.of(apify), "APIFY",
                new ContactFallbackService(() -> List.of()), discrepancyPort, Duration.ofSeconds(2));

        GuestReply reply = apifyUseCase.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.APARTAMENTOS, List.of(), Locale.ENGLISH);

        assertThat(reply.grounded()).isFalse();
        assertThat(reply.fallback()).isTrue();
        assertThat(reply.sources()).extracting(source -> source.type()).containsExactly(SourceType.FALLBACK);
        assertThat(reply.answer()).doesNotContainIgnoringCase("available for those dates");
    }

    @Test
    void distinguishesSourceFailureFromTimeoutButUsesTheSameControlledFallback() {
        when(misterPlan.checkAvailability(any())).thenThrow(AvailabilitySourceException.failure());
        when(booking.checkAvailability(any())).thenThrow(AvailabilitySourceException.timeout());

        GuestReply reply = useCase.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.HOTEL_RURAL, List.of(), Locale.forLanguageTag("es"));

        assertThat(reply.answer()).containsIgnoringCase("no podemos confirmar");
        assertThat(reply.grounded()).isFalse();
        assertThat(reply.fallback()).isTrue();
    }

    @Test
    void treatsUnsupportedOrAmbiguousPrimaryResultsAsUnconfirmed() {
        when(misterPlan.checkAvailability(any())).thenReturn(
                new AvailabilityResult(
                        SourceType.MISTER_PLAN,
                        null,
                        List.of(),
                        Instant.parse("2027-01-01T00:00:00Z"),
                        false));
        when(booking.enabled()).thenReturn(false);

        GuestReply reply = useCase.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.HOTEL_RURAL, List.of(), Locale.ENGLISH);

        assertThat(reply.fallback()).isTrue();
        assertThat(reply.grounded()).isFalse();
        assertThat(reply.confirmationRequired()).isFalse();
        assertThat(reply.answer()).containsIgnoringCase("cannot confirm");
    }

    @Test
    void asksForChildrenAgesOnlyWhenTheDiscoveredPrimaryCapabilityRequiresThem() {
        when(misterPlan.checkAvailability(any())).thenThrow(AvailabilitySourceException.missingChildrenAges());
        when(booking.enabled()).thenReturn(false);

        GuestReply reply = useCase.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.HOTEL_RURAL, null, Locale.ENGLISH);

        assertThat(reply.answer()).containsIgnoringCase("ages of any children");
        assertThat(reply.fallback()).isFalse();
    }

    @Test
    void disabledProvidersAreNotCalledAndCannotProduceConfirmedAvailability() {
        when(misterPlan.enabled()).thenReturn(false);
        when(booking.enabled()).thenReturn(false);

        GuestReply reply = useCase.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.HOTEL_RURAL, List.of(), Locale.ENGLISH);

        assertThat(reply.fallback()).isTrue();
        assertThat(reply.grounded()).isFalse();
        assertThat(reply.answer()).containsIgnoringCase("cannot confirm");
        verify(misterPlan, never()).checkAvailability(any());
        verify(booking, never()).checkAvailability(any());
    }

    @Test
    void cancelsOutstandingPrimaryCallWhenTheChatDeadlineExpires() throws InterruptedException {
        CountDownLatch callStarted = new CountDownLatch(1);
        CountDownLatch callCancelled = new CountDownLatch(1);
        when(misterPlan.checkAvailability(any())).thenAnswer(invocation -> {
            callStarted.countDown();
            try {
                new CountDownLatch(1).await();
            } catch (InterruptedException exception) {
                callCancelled.countDown();
                Thread.currentThread().interrupt();
                throw AvailabilitySourceException.timeout();
            }
            return result(SourceType.MISTER_PLAN, true, true);
        });
        CheckAvailabilityUseCase shortDeadline = new CheckAvailabilityUseCase(
                misterPlan, List.of(booking), "OFFICIAL",
                new ContactFallbackService(() -> List.of()), discrepancyPort, Duration.ofMillis(100));

        GuestReply reply = shortDeadline.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.HOTEL_RURAL, List.of(), Locale.ENGLISH);

        assertThat(reply.fallback()).isTrue();
        assertThat(callStarted.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(callCancelled.await(1, TimeUnit.SECONDS)).isTrue();
    }

    @Test
    void contactFallbackRetainsConfiguredPhoneWhatsappEmailPriority() {
        when(misterPlan.checkAvailability(any())).thenThrow(AvailabilitySourceException.failure());
        when(booking.enabled()).thenReturn(false);
        ContactFallbackService orderedContacts = new ContactFallbackService(() -> List.of(
                new ContactOption(ContactChannel.PHONE, "+10000000001"),
                new ContactOption(ContactChannel.WHATSAPP, "+10000000002"),
                new ContactOption(ContactChannel.EMAIL, "guest@example.test")));
        CheckAvailabilityUseCase contactsUseCase = new CheckAvailabilityUseCase(
                misterPlan, List.of(booking), "OFFICIAL", orderedContacts,
                discrepancyPort, Duration.ofSeconds(2));

        GuestReply reply = contactsUseCase.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.HOTEL_RURAL, List.of(), Locale.ENGLISH);

        assertThat(reply.answer()).containsSubsequence("phone:", "WhatsApp:", "email:");
        assertThat(reply.fallback()).isTrue();
    }

    @Test
    void bookingProviderSelectsOnlyTheConfiguredSupplementaryAdapter() {
        AvailabilityPort apify = mock(AvailabilityPort.class);
        when(apify.source()).thenReturn(SourceType.BOOKING_APIFY);
        when(apify.enabled()).thenReturn(true);
        when(misterPlan.checkAvailability(any())).thenReturn(result(SourceType.MISTER_PLAN, true, true));
        when(booking.checkAvailability(any())).thenReturn(result(SourceType.BOOKING_OFFICIAL, true, true));
        when(apify.checkAvailability(any())).thenReturn(result(SourceType.BOOKING_APIFY, true, true));
        CheckAvailabilityUseCase apifyOnly = new CheckAvailabilityUseCase(
                misterPlan, List.of(booking, apify), "APIFY",
                new ContactFallbackService(() -> List.of()), discrepancyPort, Duration.ofSeconds(2));

        GuestReply reply = apifyOnly.checkAvailability(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                AccommodationId.HOTEL_RURAL, List.of(), Locale.ENGLISH);

        assertThat(reply.sources()).extracting(source -> source.type())
                .containsExactly(SourceType.MISTER_PLAN, SourceType.BOOKING_APIFY);
        verify(booking, never()).checkAvailability(any());
        verify(apify).checkAvailability(any());
    }

    private AvailabilityResult result(SourceType source, Boolean available, boolean confirmationRequired) {
        return new AvailabilityResult(source, available, List.of(), Instant.parse("2027-01-01T00:00:00Z"),
                confirmationRequired);
    }
}
