package com.diegus.chatbotlallastra.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class RoomConfigurationTest {
    @Test
    void normalizesApprovedContextAndMode() {
        RoomConfiguration configuration = new RoomConfiguration(
                "catalog", "doble", 2, 90, 2, false);

        assertThat(configuration.context()).isEqualTo("CATALOG");
        assertThat(configuration.mode()).isEqualTo("DOBLE");
    }

    @Test
    void permitsMissingBedWidthWithoutInventingIt() {
        RoomConfiguration configuration = new RoomConfiguration(
                "CATALOG", "INDIVIDUAL", 1, null, 1, false);

        assertThat(configuration.bedWidthCm()).isNull();
    }

    @Test
    void rejectsInvalidConfigurationValues() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RoomConfiguration("", "DOBLE", 1, 150, 2, false));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RoomConfiguration("CATALOG", "DOBLE", 0, 150, 2, false));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RoomConfiguration("CATALOG", "DOBLE", 1, 0, 2, false));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RoomConfiguration("CATALOG", "DOBLE", 1, 150, 0, false));
    }
}
