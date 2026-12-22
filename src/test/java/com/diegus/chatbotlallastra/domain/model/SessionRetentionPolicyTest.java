package com.diegus.chatbotlallastra.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class SessionRetentionPolicyTest {

    private final SessionRetentionPolicy policy = SessionRetentionPolicy.fixed();

    @Test
    void expiresExactlyThirtyDaysAfterLastActivity() {
        Instant lastActivity = Instant.parse("2026-01-01T10:00:00Z");

        assertThat(policy.expirationFrom(lastActivity))
                .isEqualTo(Instant.parse("2026-01-31T10:00:00Z"));
    }

    @Test
    void sessionRemainsActiveAtTheThirtyDayBoundary() {
        Instant lastActivity = Instant.parse("2026-01-01T10:00:00Z");

        assertThat(policy.isExpired(lastActivity, Instant.parse("2026-01-31T10:00:00Z")))
                .isFalse();
    }

    @Test
    void expiresOnlyAfterMoreThanThirtyDaysOfInactivity() {
        Instant lastActivity = Instant.parse("2026-01-01T10:00:00Z");

        assertThat(policy.isExpired(lastActivity, Instant.parse("2026-01-31T10:00:00.000000001Z")))
                .isTrue();
    }
}
