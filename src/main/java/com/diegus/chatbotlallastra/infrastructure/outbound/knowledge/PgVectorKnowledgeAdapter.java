package com.diegus.chatbotlallastra.infrastructure.outbound.knowledge;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeIndexPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import com.diegus.chatbotlallastra.infrastructure.observability.PrivacySafeLogger;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HexFormat;

@Component
public final class PgVectorKnowledgeAdapter implements KnowledgeSearchPort, KnowledgeIndexPort {
    private static final PrivacySafeLogger PRIVACY_LOGGER = new PrivacySafeLogger();
    private static final int RESULT_LIMIT = 5;
    private static final double MIN_SIMILARITY = 0.65;

    private final VectorStore vectorStore;
    private final JdbcTemplate jdbcTemplate;
    private final Duration ragTimeout;

    public PgVectorKnowledgeAdapter(
            VectorStore vectorStore,
            JdbcTemplate jdbcTemplate,
            AssistantProperties properties) {
        this.vectorStore = vectorStore;
        this.jdbcTemplate = jdbcTemplate;
        this.ragTimeout = Duration.ofMillis(properties.timeouts().ragMs());
    }

    @Override
    public List<KnowledgeDocument> search(String query, AccommodationId accommodation) {
        if (accommodation == null) {
            return List.of();
        }
        var filter = new FilterExpressionBuilder().eq("accommodation", accommodation.name()).build();
        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(RESULT_LIMIT)
                .similarityThreshold(MIN_SIMILARITY)
                .filterExpression(filter)
                .build();
        List<Document> documents;
        try {
            documents = CancelableCall.call(() -> vectorStore.similaritySearch(request), ragTimeout);
        } catch (KnowledgeCallTimeoutException exception) {
            PRIVACY_LOGGER.degraded(
                    PrivacySafeLogger.Adapter.KNOWLEDGE_RETRIEVAL, PrivacySafeLogger.Reason.TIMEOUT);
            throw exception;
        } catch (RuntimeException exception) {
            PRIVACY_LOGGER.degraded(
                    PrivacySafeLogger.Adapter.KNOWLEDGE_RETRIEVAL, PrivacySafeLogger.Reason.PROVIDER_ERROR);
            throw exception;
        }
        if (documents == null) {
            return List.of();
        }
        return documents.stream()
                .filter(document -> accommodation.name().equals(document.getMetadata().get("accommodation")))
                .map(this::fromDocument)
                .toList();
    }

    @Override
    public void index(List<KnowledgeDocument> documents) {
        if (documents.isEmpty()) {
            return;
        }
        Map<String, List<KnowledgeDocument>> byPage = new java.util.LinkedHashMap<>();
        for (KnowledgeDocument document : documents) {
            byPage.computeIfAbsent(document.source().reference(), ignored -> new ArrayList<>()).add(document);
        }
        for (Map.Entry<String, List<KnowledgeDocument>> page : byPage.entrySet()) {
            String contentHash = contentHash(page.getValue());
            List<String> storedHashes = jdbcTemplate.query(
                    "SELECT DISTINCT metadata ->> 'contentHash' AS content_hash "
                            + "FROM vector_store WHERE metadata ->> 'sourceReference' = ?",
                    (result, row) -> result.getString("content_hash"), page.getKey());
            if (storedHashes.size() == 1 && contentHash.equals(storedHashes.getFirst())) {
                continue;
            }
            List<String> oldIds = jdbcTemplate.query(
                    "SELECT id::text AS id FROM vector_store WHERE metadata ->> 'sourceReference' = ?",
                    (result, row) -> result.getString("id"), page.getKey());
            List<Document> indexed = new ArrayList<>(page.getValue().size());
            List<String> newIds = new ArrayList<>(page.getValue().size());
            for (int ordinal = 0; ordinal < page.getValue().size(); ordinal++) {
                KnowledgeDocument document = page.getValue().get(ordinal);
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("accommodation", document.accommodation().name());
                metadata.put("sourceType", document.source().type().name());
                metadata.put("sourceLabel", document.source().label());
                metadata.put("sourceReference", document.source().reference());
                metadata.put("contentHash", contentHash);
                metadata.put("chunkOrdinal", ordinal);
                indexed.add(new Document(document.id(), document.content(), metadata));
                newIds.add(document.id());
            }
            vectorStore.add(indexed);
            List<String> staleIds = oldIds.stream().filter(id -> !newIds.contains(id)).toList();
            if (!staleIds.isEmpty()) {
                vectorStore.delete(staleIds);
            }
        }
    }

    private String contentHash(List<KnowledgeDocument> documents) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            documents.stream().map(KnowledgeDocument::content).forEach(content -> {
                digest.update(content.getBytes(StandardCharsets.UTF_8));
                digest.update((byte) 0);
            });
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private KnowledgeDocument fromDocument(Document document) {
        Map<String, Object> metadata = document.getMetadata();
        String reference = (String) metadata.get("sourceReference");
        SourceAttribution source = new SourceAttribution(
                SourceType.WEB,
                (String) metadata.getOrDefault("sourceLabel", "Official website"),
                reference);
        AccommodationId accommodation = AccommodationId.valueOf((String) metadata.get("accommodation"));
        return new KnowledgeDocument(document.getId(), accommodation, document.getText(), source);
    }
}
