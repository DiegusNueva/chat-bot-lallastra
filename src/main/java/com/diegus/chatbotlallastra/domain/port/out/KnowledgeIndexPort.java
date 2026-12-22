package com.diegus.chatbotlallastra.domain.port.out;

import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;

import java.util.List;

public interface KnowledgeIndexPort {
    void index(List<KnowledgeDocument> documents);
}
