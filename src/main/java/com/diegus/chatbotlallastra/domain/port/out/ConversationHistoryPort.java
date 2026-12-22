package com.diegus.chatbotlallastra.domain.port.out;

import com.diegus.chatbotlallastra.domain.model.ConversationSession;
import com.diegus.chatbotlallastra.domain.model.SessionAuditRecord;

import java.util.Optional;
import java.util.UUID;

public interface ConversationHistoryPort {

    Optional<ConversationSession> findActive(UUID sessionId);

    void save(ConversationSession session);

    void recordAudit(SessionAuditRecord auditRecord);

    int deleteExpiredSessions();
}
