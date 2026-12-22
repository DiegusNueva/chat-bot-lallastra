package com.diegus.chatbotlallastra.domain.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AvailabilityQueryTest {
    @Test
    void validatesStayDetailsAndCreatesAnImmutableNormalizedQuery() {
        List<Integer> ages = new ArrayList<>(List.of(4, 8));
        AvailabilityQuery query = new AvailabilityQuery(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                ages, AccommodationId.APARTAMENTOS);
        ages.add(12);

        assertThat(query.childrenAges()).containsExactly(4, 8);
        assertThat(query.accommodationTypeValue()).isEqualTo("apartamentos");
        assertThatThrownBy(() -> new AvailabilityQuery(
                LocalDate.parse("2027-06-12"), LocalDate.parse("2027-06-12"), 2,
                List.of(), AccommodationId.HOTEL_RURAL)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AvailabilityQuery(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 0,
                List.of(), AccommodationId.HOTEL_RURAL)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AvailabilityQuery(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                List.of(-1), AccommodationId.HOTEL_RURAL)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AvailabilityQuery(
                LocalDate.parse("2027-06-10"), LocalDate.parse("2027-06-12"), 2,
                java.util.Arrays.asList((Integer) null), AccommodationId.HOTEL_RURAL))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
