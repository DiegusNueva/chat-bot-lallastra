package com.diegus.chatbotlallastra.domain.port.out;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.CatalogAccommodation;
import com.diegus.chatbotlallastra.domain.model.CatalogApartment;
import com.diegus.chatbotlallastra.domain.model.CatalogRoom;
import com.diegus.chatbotlallastra.domain.model.CatalogSeason;
import com.diegus.chatbotlallastra.domain.model.GuestInformationCatalog;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PropertyCatalogPort {
    Optional<CatalogAccommodation> findAccommodation(AccommodationId accommodation);

    List<CatalogRoom> findRooms(AccommodationId accommodation);

    List<CatalogApartment> findApartments(AccommodationId accommodation);

    Optional<CatalogSeason> findSeason(LocalDate date);

    Optional<GuestInformationCatalog> findGuestInformation(AccommodationId accommodation);
}
