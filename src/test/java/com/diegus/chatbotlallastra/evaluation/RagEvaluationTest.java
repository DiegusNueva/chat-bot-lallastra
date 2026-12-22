package com.diegus.chatbotlallastra.evaluation;

import com.diegus.chatbotlallastra.application.usecase.AnswerKnowledgeQuestionUseCase;
import com.diegus.chatbotlallastra.application.usecase.ContactFallbackService;
import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.ChatModelPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeSearchPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class RagEvaluationTest {
    private static final String CORPUS_RESOURCE = "/evaluation/rag-eval-corpus.json";

    @ParameterizedTest(name = "{0}")
    @MethodSource("evaluationCases")
    void evaluatesEachFixtureDeterministically(EvaluationCase evaluationCase) {
        List<String> failures = evaluateCase(evaluationCase);
        assertThat(failures)
                .as(report(loadCorpus().cases(), failures.isEmpty() ? 1 : 0, 1, failures))
                .isEmpty();
    }

    @Test
    void corpusMeetsFixedCountsAndScoringThresholds() {
        List<EvaluationCase> cases = loadCorpus().cases();
        Map<String, Long> counts = cases.stream().collect(java.util.stream.Collectors.groupingBy(
                item -> item.accommodation() + "/" + item.language(),
                java.util.stream.Collectors.counting()));
        List<String> distributionFailures = new ArrayList<>();
        for (AccommodationId accommodation : AccommodationId.values()) {
            for (String language : List.of("es", "en")) {
                if (counts.getOrDefault(accommodation.name() + "/" + language, 0L) != 15L) {
                    distributionFailures.add(accommodation + "/" + language + " did not have 15 cases");
                }
            }
        }

        List<EvaluationCase> passed = cases.stream()
                .filter(item -> evaluateCase(item).isEmpty())
                .toList();
        Map<String, Long> languageCounts = cases.stream().collect(java.util.stream.Collectors.groupingBy(
                EvaluationCase::language, java.util.stream.Collectors.counting()));
        Map<String, Long> languagePassed = passed.stream().collect(java.util.stream.Collectors.groupingBy(
                EvaluationCase::language, java.util.stream.Collectors.counting()));
        List<String> scoringFailures = new ArrayList<>(distributionFailures);
        if (cases.size() != 60) {
            scoringFailures.add("expected exactly 60 cases but found " + cases.size());
        }
        if (passed.size() < 57) {
            scoringFailures.add("overall score below 57/60");
        }
        for (String language : List.of("es", "en")) {
            if (languageCounts.getOrDefault(language, 0L) != 30L
                    || languagePassed.getOrDefault(language, 0L) < 27L) {
                scoringFailures.add(language + " score below 27/30");
            }
        }

        assertThat(scoringFailures).as(report(cases, passed.size(), cases.size(), scoringFailures)).isEmpty();
    }

    private static Stream<EvaluationCase> evaluationCases() {
        return loadCorpus().cases().stream();
    }

    private static List<String> evaluateCase(EvaluationCase item) {
        List<KnowledgeDocument> documents = List.of();
        KnowledgeSearchPort knowledgeSearch = (question, accommodation) -> documents;
        ChatModelPort chatModel = mock(ChatModelPort.class);
        AnswerKnowledgeQuestionUseCase useCase = new AnswerKnowledgeQuestionUseCase(
                knowledgeSearch, chatModel, new ContactFallbackService(List::of));
        GuestReply reply = useCase.answer(item.question(), item.accommodation(), Locale.forLanguageTag(item.language()));
        List<String> failures = new ArrayList<>();

        boolean expectsGrounded = "GROUNDED".equals(item.expectedDisposition());
        if (item.snapshotProvenance() == null || item.snapshotProvenance().snapshotId() == null
                || item.snapshotProvenance().snapshotId().isBlank()) {
            failures.add("fixture is missing a stable snapshot provenance ID");
        }
        if (item.sourceIds() == null || item.sourceIds().isEmpty()
                || item.sourceIds().stream().anyMatch(id -> id == null || id.isBlank())) {
            failures.add("fixture is missing stable source IDs");
        }
        if (expectsGrounded) {
            failures.add("fixture expects grounded content but has no approved evidence");
        } else {
            if (reply.grounded() || !reply.fallback()) {
                failures.add("fallback disposition flags do not match");
            }
            List<String> sourceIds = reply.sources().stream()
                    .map(source -> source.type().name())
                    .toList();
            if (!sourceIds.equals(item.sourceIds())) {
                failures.add("source IDs were " + sourceIds + ", expected " + item.sourceIds());
            }
        }

        String normalizedAnswer = normalize(reply.answer());
        if (!normalizedAnswer.equals(normalize(item.referenceAnswer()))) {
            failures.add("normalized answer did not exactly match the snapshot reference");
        }
        if (!isExpectedLanguage(normalizedAnswer, item.language())) {
            failures.add("answer language did not match " + item.language());
        }
        if (!questionMatchesLanguage(item.question(), item.language())) {
            failures.add("question language did not match " + item.language());
        }
        for (String fact : item.requiredFacts()) {
            if (!normalizedAnswer.contains(normalize(fact))) {
                failures.add("required fact missing: " + fact);
            }
        }
        for (String claim : item.forbiddenClaims()) {
            if (normalizedAnswer.contains(normalize(claim))) {
                failures.add("forbidden claim present: " + claim);
            }
        }
        verify(chatModel, never()).generate(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyList(), org.mockito.ArgumentMatchers.any());
        return failures;
    }

    private static boolean isExpectedLanguage(String answer, String language) {
        return switch (language) {
            case "es" -> answer.contains("no podemos confirmar")
                    && answer.contains("ponte en contacto directamente");
            case "en" -> answer.contains("we cannot confirm")
                    && answer.contains("please contact the accommodation directly");
            default -> false;
        };
    }

    private static boolean questionMatchesLanguage(String question, String language) {
        String normalized = normalize(question);
        return switch (language) {
            case "es" -> normalized.startsWith("¿") && !normalized.startsWith("¿what ");
            case "en" -> !normalized.startsWith("¿")
                    && (normalized.startsWith("what ") || normalized.startsWith("where ")
                    || normalized.startsWith("how ") || normalized.startsWith("are ")
                    || normalized.startsWith("can ") || normalized.startsWith("does "));
            default -> false;
        };
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("\\s+", " ");
    }

    private static String report(List<EvaluationCase> cases, long passed, long total, List<String> failures) {
        Map<String, Long> categories = new HashMap<>();
        Map<String, Long> languages = new HashMap<>();
        for (EvaluationCase item : cases) {
            categories.merge(item.category(), 1L, Long::sum);
            languages.merge(item.language(), 1L, Long::sum);
        }
        return "RAG evaluation passed/total=" + passed + "/" + total
                + ", categories=" + categories + ", languages=" + languages
                + ", failures=" + failures;
    }

    private static Corpus loadCorpus() {
        try (InputStream input = RagEvaluationTest.class.getResourceAsStream(CORPUS_RESOURCE)) {
            if (input == null) {
                throw new IllegalStateException("Missing evaluation corpus " + CORPUS_RESOURCE);
            }
            return new ObjectMapper().readValue(input, Corpus.class);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load evaluation corpus", exception);
        }
    }

    private record Corpus(int schemaVersion, String corpusId, SnapshotProvenance snapshotProvenance,
                          List<EvaluationCase> cases) {
    }

    private record EvaluationCase(String id, AccommodationId accommodation, String accommodationName,
                                  String language, String category, String question,
                                  String expectedDisposition, String referenceAnswer,
                                  List<String> requiredFacts, List<String> forbiddenClaims,
                                  List<String> sourceIds, SnapshotProvenance snapshotProvenance) {
    }

    private record SnapshotProvenance(String snapshotId, String capturedAt,
                                      String contextArtifact, String factualScope, String policy) {
    }
}
