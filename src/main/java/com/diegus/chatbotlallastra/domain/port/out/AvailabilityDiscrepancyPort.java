package com.diegus.chatbotlallastra.domain.port.out;

import com.diegus.chatbotlallastra.domain.model.SourceType;

public interface AvailabilityDiscrepancyPort {
    void recordDiscrepancy(
            SourceType authoritativeSource,
            boolean authoritativeAvailability,
            SourceType supplementarySource,
            boolean supplementaryAvailability);
}
