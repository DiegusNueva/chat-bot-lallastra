package com.diegus.chatbotlallastra.domain.port.out;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;

import java.util.List;

public interface KnowledgeSearchPort {
    List<KnowledgeDocument> search(String query, AccommodationId accommodation);
}
