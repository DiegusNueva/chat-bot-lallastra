package com.diegus.chatbotlallastra.infrastructure.outbound.mcp;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class AvailabilityDiscrepancyLoggerTest {
    @Test
    void recordsOnlySourceIdentifiersAndConciseStatuses() {
        Logger logger = (Logger) LoggerFactory.getLogger(AvailabilityDiscrepancyLogger.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            new AvailabilityDiscrepancyLogger().recordDiscrepancy(
                    SourceType.MISTER_PLAN, false, SourceType.BOOKING_OFFICIAL, true);

            ILoggingEvent event = appender.list.getFirst();
            Map<String, String> fields = event.getKeyValuePairs().stream()
                    .collect(Collectors.toMap(pair -> pair.key, pair -> String.valueOf(pair.value)));
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(fields).containsExactlyInAnyOrderEntriesOf(Map.of(
                    "event", "availability_discrepancy",
                    "authoritativeSource", "MISTER_PLAN",
                    "authoritativeStatus", "UNAVAILABLE",
                    "supplementarySource", "BOOKING_OFFICIAL",
                    "supplementaryStatus", "AVAILABLE"));
            assertThat(event.getFormattedMessage())
                    .isEqualTo("Operational availability sources returned different statuses")
                    .doesNotContain("2027", "session", "token", "guest");
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void recordsApifySourceWithoutIncludingRequestOrProviderPayloadData() {
        Logger logger = (Logger) LoggerFactory.getLogger(AvailabilityDiscrepancyLogger.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            new AvailabilityDiscrepancyLogger().recordDiscrepancy(
                    SourceType.MISTER_PLAN, true, SourceType.BOOKING_APIFY, false);

            ILoggingEvent event = appender.list.getFirst();
            Map<String, String> fields = event.getKeyValuePairs().stream()
                    .collect(Collectors.toMap(pair -> pair.key, pair -> String.valueOf(pair.value)));
            assertThat(fields).containsExactlyInAnyOrderEntriesOf(Map.of(
                    "event", "availability_discrepancy",
                    "authoritativeSource", "MISTER_PLAN",
                    "authoritativeStatus", "AVAILABLE",
                    "supplementarySource", "BOOKING_APIFY",
                    "supplementaryStatus", "UNAVAILABLE"));
            assertThat(event.getFormattedMessage())
                    .isEqualTo("Operational availability sources returned different statuses")
                    .doesNotContain("2027", "session", "token", "guest", "credential", "payload");
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
