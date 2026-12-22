package com.diegus.chatbotlallastra.infrastructure.outbound.persistence;

import com.diegus.chatbotlallastra.domain.model.ConversationSession;
import com.diegus.chatbotlallastra.domain.model.LanguageCode;
import com.diegus.chatbotlallastra.domain.model.SessionRetentionPolicy;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
class ConversationHistoryAdapterTest {

    private static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");

    @Container
    private static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17");

    private static JdbcTemplate sharedJdbcTemplate;
    private JdbcTemplate jdbcTemplate;
    private ConversationHistoryAdapter adapter;

    @BeforeAll
    static void migrateSchema() {
        sharedJdbcTemplate = new JdbcTemplate(new DriverManagerDataSource(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()));
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    @BeforeEach
    void setUp() {
        jdbcTemplate = sharedJdbcTemplate;
        jdbcTemplate.update("TRUNCATE TABLE session_audit, conversation_session CASCADE");
        adapter = new ConversationHistoryAdapter(
                jdbcTemplate,
                SessionRetentionPolicy.fixed(),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void sessionContextPersistsAcrossAdapterInstances() {
        UUID sessionId = UUID.randomUUID();
        adapter.save(session(sessionId, NOW.minusSeconds(60)));

        ConversationHistoryAdapter restartedAdapter = new ConversationHistoryAdapter(
                jdbcTemplate,
                SessionRetentionPolicy.fixed(),
                Clock.fixed(NOW, ZoneOffset.UTC));

        assertThat(restartedAdapter.findActive(sessionId))
                .isPresent()
                .get()
                .extracting(ConversationSession::sessionId)
                .isEqualTo(sessionId);
    }

    @Test
    void sessionAtThirtyDayBoundaryRemainsAvailable() {
        ConversationSession session = session(
                UUID.randomUUID(),
                NOW.minusSeconds(30L * 24 * 60 * 60));
        adapter.save(session);

        assertThat(adapter.findActive(session.sessionId())).contains(session);
    }

    @Test
    void sessionOlderThanThirtyDaysIsUnavailableAndDeletedByCleanup() {
        ConversationSession session = session(
                UUID.randomUUID(),
                NOW.minusSeconds(30L * 24 * 60 * 60 + 1));
        adapter.save(session);

        assertThat(adapter.findActive(session.sessionId())).isEmpty();
        assertThat(adapter.deleteExpiredSessions()).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM conversation_session", Integer.class)).isZero();
    }

    @Test
    void reusingExpiredSessionIdCanOnlyPersistFreshContext() {
        UUID sessionId = UUID.randomUUID();
        adapter.save(session(
                sessionId,
                NOW.minusSeconds(30L * 24 * 60 * 60 + 1)));
        assertThat(adapter.findActive(sessionId)).isEmpty();

        ConversationSession fresh = session(sessionId, NOW);
        adapter.save(fresh);

        assertThat(adapter.findActive(sessionId)).contains(fresh);
    }

    @Test
    void persistedSchemaContainsNoMessageOrCredentialFields() {
        List<String> columnNames = jdbcTemplate.queryForList("""
                SELECT column_name
                FROM information_schema.columns
                WHERE table_schema = current_schema()
                  AND table_name IN ('conversation_session', 'session_audit')
                """, String.class);

        assertThat(columnNames)
                .doesNotContain("message", "message_body", "api_key", "token", "credential");
    }

    private ConversationSession session(UUID id, Instant lastActivity) {
        return new ConversationSession(
                id,
                null,
                LocalDate.parse("2026-07-12"),
                LocalDate.parse("2026-07-15"),
                2,
                List.of(),
                LanguageCode.EN,
                lastActivity,
                lastActivity,
                SessionRetentionPolicy.fixed().expirationFrom(lastActivity));
    }
}
