package com.diegus.chatbotlallastra.domain.port.out;

import com.diegus.chatbotlallastra.domain.model.AvailabilityQuery;
import com.diegus.chatbotlallastra.domain.model.AvailabilityResult;
import com.diegus.chatbotlallastra.domain.model.SourceType;

public interface AvailabilityPort {
    SourceType source();

    boolean enabled();

    AvailabilityResult checkAvailability(AvailabilityQuery query);
}
