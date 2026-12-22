package com.diegus.chatbotlallastra.domain.port.out;

import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;

import java.util.List;
import java.util.Locale;

public interface ChatModelPort {
    String generate(String question, List<KnowledgeDocument> evidence, Locale language);

    default String generateStructured(String instruction, Locale language) {
        return generate(instruction, List.of(), language);
    }
}
