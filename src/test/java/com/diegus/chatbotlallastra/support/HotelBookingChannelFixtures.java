package com.diegus.chatbotlallastra.support;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;

import java.util.List;

public final class HotelBookingChannelFixtures {
    public static final int AZUL_ID = 101;
    public static final int ROJA_ID = 102;
    public static final int VERDE_ID = 103;
    public static final int AMARILLA_ID = 104;
    public static final int ROSA_ID = 105;
    public static final int HIDRO_ID = 106;
    public static final int DUCHA_ID = 107;
    public static final int GOLPECERI_ID = 2;

    public static final List<String> BOOKING_ROOMS = List.of(
            "Azul", "Verde", "Amarilla", "Roja", "Ducha");

    private HotelBookingChannelFixtures() {
    }

    public static AccommodationId accommodationFor(String unitName) {
        return "Golpeceri".equalsIgnoreCase(unitName)
                ? AccommodationId.APARTAMENTOS : AccommodationId.HOTEL_RURAL;
    }
}
