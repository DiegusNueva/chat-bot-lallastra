package com.diegus.chatbotlallastra.domain.port.out;

import com.diegus.chatbotlallastra.domain.model.BookingDestination;
import com.diegus.chatbotlallastra.domain.model.BookingRedirectionRequest;

public interface BookingRedirectionPort {
    BookingDestination resolve(BookingRedirectionRequest request);
}
