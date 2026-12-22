package com.diegus.chatbotlallastra.infrastructure.outbound.mcp;

import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.AvailabilityDiscrepancyPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AvailabilityDiscrepancyLogger implements AvailabilityDiscrepancyPort {
    private static final Logger LOGGER = LoggerFactory.getLogger(AvailabilityDiscrepancyLogger.class);

    @Override
    public void recordDiscrepancy(
            SourceType authoritativeSource,
            boolean authoritativeAvailability,
            SourceType supplementarySource,
            boolean supplementaryAvailability) {
        LOGGER.atWarn()
                .addKeyValue("event", "availability_discrepancy")
                .addKeyValue("authoritativeSource", authoritativeSource.name())
                .addKeyValue("authoritativeStatus", status(authoritativeAvailability))
                .addKeyValue("supplementarySource", supplementarySource.name())
                .addKeyValue("supplementaryStatus", status(supplementaryAvailability))
                .log("Operational availability sources returned different statuses");
    }

    private String status(boolean available) {
        return available ? "AVAILABLE" : "UNAVAILABLE";
    }
}
