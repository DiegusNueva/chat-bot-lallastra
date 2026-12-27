package com.diegus.chatbotlallastra.infrastructure.outbound.persistence;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.ConversationSession;
import com.diegus.chatbotlallastra.domain.model.LanguageCode;
import com.diegus.chatbotlallastra.domain.model.SessionAuditRecord;
import com.diegus.chatbotlallastra.domain.model.SessionRetentionPolicy;
import com.diegus.chatbotlallastra.domain.port.out.ConversationHistoryPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
public class ConversationHistoryAdapter implements ConversationHistoryPort {

    private static final String FIND_SESSION_SQL = """
            SELECT session_id, accommodation, arrival_date, departure_date, adults, children_ages,
                   extra_bed, language, created_at, last_activity_at, expires_at
            FROM conversation_session
            WHERE session_id = ?
            """;

    private final JdbcTemplate jdbcTemplate;
    private final SessionRetentionPolicy retentionPolicy;
    private final Clock clock;

    public ConversationHistoryAdapter(
            JdbcTemplate jdbcTemplate,
            SessionRetentionPolicy retentionPolicy,
            Clock clock) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate);
        this.retentionPolicy = Objects.requireNonNull(retentionPolicy);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public Optional<ConversationSession> findActive(UUID sessionId) {
        return jdbcTemplate.query(FIND_SESSION_SQL, sessionRowMapper(), sessionId)
                .stream()
                .filter(session -> !retentionPolicy.isExpired(session.lastActivityAt(), clock.instant()))
                .findFirst();
    }

    @Override
    public void save(ConversationSession session) {
        Objects.requireNonNull(session, "session must not be null");
        jdbcTemplate.update("""
                        INSERT INTO conversation_session (
                            session_id, accommodation, arrival_date, departure_date, adults,
                            children_ages, extra_bed, language, created_at, last_activity_at, expires_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (session_id) DO UPDATE SET
                            accommodation = EXCLUDED.accommodation,
                            arrival_date = EXCLUDED.arrival_date,
                            departure_date = EXCLUDED.departure_date,
                            adults = EXCLUDED.adults,
                            children_ages = EXCLUDED.children_ages,
                            extra_bed = EXCLUDED.extra_bed,
                            language = EXCLUDED.language,
                            created_at = EXCLUDED.created_at,
                            last_activity_at = EXCLUDED.last_activity_at,
                            expires_at = EXCLUDED.expires_at
                        """,
                session.sessionId(),
                session.accommodation() == null ? null : session.accommodation().name(),
                session.arrivalDate(),
                session.departureDate(),
                session.adults(),
                session.childrenAges().stream().map(String::valueOf).collect(Collectors.joining(",")),
                session.extraBed(),
                session.language().name(),
                Timestamp.from(session.createdAt()),
                Timestamp.from(session.lastActivityAt()),
                Timestamp.from(session.expiresAt()));
    }

    @Override
    public void recordAudit(SessionAuditRecord auditRecord) {
        Objects.requireNonNull(auditRecord, "auditRecord must not be null");
        jdbcTemplate.update("""
                        INSERT INTO session_audit (session_id, source_id, outcome, created_at)
                        VALUES (?, ?, ?, ?)
                        """,
                auditRecord.sessionId(),
                auditRecord.sourceId(),
                auditRecord.outcome(),
                Timestamp.from(auditRecord.createdAt()));
    }

    @Override
    public int deleteExpiredSessions() {
        Instant cutoff = clock.instant().minus(retentionPolicy.retentionPeriod());
        return jdbcTemplate.update(
                "DELETE FROM conversation_session WHERE last_activity_at < ?",
                Timestamp.from(cutoff));
    }

    private RowMapper<ConversationSession> sessionRowMapper() {
        return (resultSet, rowNumber) -> mapSession(resultSet);
    }

    private ConversationSession mapSession(ResultSet resultSet) throws SQLException {
        String accommodation = resultSet.getString("accommodation");
        String childrenAges = resultSet.getString("children_ages");
        return new ConversationSession(
                resultSet.getObject("session_id", UUID.class),
                accommodation == null ? null : AccommodationId.valueOf(accommodation),
                resultSet.getObject("arrival_date", LocalDate.class),
                resultSet.getObject("departure_date", LocalDate.class),
                (Integer) resultSet.getObject("adults"),
                parseChildrenAges(childrenAges),
                resultSet.getBoolean("extra_bed"),
                LanguageCode.valueOf(resultSet.getString("language")),
                resultSet.getTimestamp("created_at").toInstant(),
                resultSet.getTimestamp("last_activity_at").toInstant(),
                resultSet.getTimestamp("expires_at").toInstant());
    }

    private List<Integer> parseChildrenAges(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(Integer::parseInt)
                .toList();
    }
}
