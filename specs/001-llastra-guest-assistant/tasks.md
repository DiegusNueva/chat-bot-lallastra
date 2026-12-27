---

description: "Task list for the La Llastra AI Guest Assistant"
---

# Tasks: La Llastra AI Guest Assistant

**Input**: Design documents from `specs/001-llastra-guest-assistant/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/`,
and `.specify/memory/constitution.md`.

**Tests**: Tests are required by the specification and plan. Every domain component and
application use case gets a pure JUnit 5 unit test with mocks where appropriate; integration,
contract, architecture, evaluation, and Testcontainers tests are complementary.

**Organization**: Tasks are grouped by the four prioritized user stories in `spec.md`.

## Phase 1: Setup

**Purpose**: Align the existing Maven project with the planned Java/Spring AI stack.

- [X] T001 [P] Update `pom.xml` with the Spring AI 2.1.x BOM, OpenAI and Ollama model starters, MCP Streamable-HTTP client, PGVector, JDBC, MVC validation, Flyway, Actuator, WireMock, ArchUnit, and Testcontainers dependencies; preserve Spring Boot 4.2.1 and Java 25; configure explicit provider selection so active model beans are unambiguous.
- [X] T002 [P] Verify `.mvn/wrapper/maven-wrapper.properties`, `mvnw`, and `mvnw.cmd` support Java 25 and the `test`, `verify`, and `spring-boot:run` goals.
- [X] T003 [P] Record the planned package layout and evaluation fixture locations in `specs/001-llastra-guest-assistant/plan.md` and ensure no future Angular client code is added to this feature.

---

## Phase 2: Foundational

**Purpose**: Establish shared domain boundaries, persistence, configuration, validation, and
privacy-safe HTTP behavior before any user story implementation.

**âš ï¸ CRITICAL**: No user story implementation starts until this phase is complete.

- [X] T004 [P] Add `src/test/java/com/diegus/chatbotlallastra/architecture/HexagonalArchitectureTest.java` to reject Spring/framework types in domain/application, enforce dependency direction through ports, reject field injection annotations (`@Autowired`, `jakarta.inject.Inject`, `jakarta.annotation.Resource`, and equivalent `javax` annotations), scan all production classes, and reject WhatsApp channel adapters or webhooks.
- [X] T005 [P] Add `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/GlobalExceptionHandlerTest.java` to verify an inbound `@RestControllerAdvice`, RFC 7807 `ProblemDetail`, `application/problem+json`, and absence of stack traces, exception class names/messages, secrets, and sensitive values.
- [X] T006 [P] Add pure-Java tests in `src/test/java/com/diegus/chatbotlallastra/domain/model/ConversationSessionTest.java` and `src/test/java/com/diegus/chatbotlallastra/domain/model/SessionRetentionPolicyTest.java` for opaque UUID sessions, optional context, invalid transitions, and the fixed 30-day sliding boundary using a controllable `Clock`.
- [X] T007 [P] Add `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/ConversationHistoryAdapterTest.java` to verify persistence across adapter instances, expiry at more than 30 days, cleanup, expired-ID reuse as empty context, and absence of secrets or unnecessary personal data.
- [X] T008 Create framework-free records/value objects `AccommodationId`, `LanguageCode`, `ConversationSession`, and `GuestMessage` in `src/main/java/com/diegus/chatbotlallastra/domain/model/`; enforce the data-model rules for required opaque UUIDs, Spanish/English language, optional dates, positive adults, and non-negative children ages.
- [X] T009 Define `ConversationHistoryPort` and `SessionRetentionPolicy` in `src/main/java/com/diegus/chatbotlallastra/domain/port/out/ConversationHistoryPort.java` and `src/main/java/com/diegus/chatbotlallastra/domain/model/SessionRetentionPolicy.java`; calculate expiry as `lastActivityAt + 30 days`, refresh it on every accepted turn, and hide expired context before cleanup.
- [X] T010 Add application-owned migration `src/main/resources/db/migration/V3__create_conversation_context_schema.sql` for minimal session context and source-audit tables with `last_activity_at`, expiry indexing, and no raw-message event storage; leave existing V1/V2 objects intact.
- [X] T011 Add `src/main/resources/db/migration/V4__create_pgvector_schema.sql` for the PGVector schema only when required by the existing database setup; do not drop or recreate indexed vector data at startup.
- [X] T012 Implement `ConversationHistoryAdapter` and `ExpiredSessionCleanupJob` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/`; persist only necessary context and source attribution, reject expired sessions, refresh activity, and delete expired related records at least daily.
- [X] T013 Bind environment-backed settings in `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/AssistantProperties.java`, `AiProviderConfiguration.java`, `src/main/resources/application.properties`, `application-local.properties`, and `application-prod.properties`; include providers, models, URLs, credentials, websites, MCP/Booking/Apify flags, CORS, input limits, C1 timeouts, fixed 30-day retention, and privacy-notice metadata using `${VAR:}` placeholders.
- [X] T014 Validate `PRIVACY_NOTICE_TEXT`, `PRIVACY_NOTICE_VERSION`, and absolute HTTP(S) `PRIVACY_NOTICE_URL` at startup in `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/`; require the bilingual FR-024 notice and fail with an actionable error when invalid or missing.
- [X] T015 Implement `GlobalExceptionHandler` and Jakarta request validation in `src/main/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/GlobalExceptionHandler.java`; return safe machine-readable `ProblemDetail` responses without internal details.
- [X] T016 Configure Actuator probes and privacy-safe structured logging in `src/main/resources/application.properties` and `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/CorsConfiguration.java`; use an explicit Angular-origin allowlist, never wildcard origins with credentials, and never log message bodies, session IDs, secrets, or unnecessary personal data.

**Checkpoint**: Domain boundaries, migrations, retention, configuration, validation, and
common REST errors are available without depending on any live provider.

---

## Phase 3: User Story 1 - Grounded Information (Priority: P1) ðŸŽ¯ MVP

**Goal**: Answer Spanish/English questions about either accommodation from curated official
website content, or provide an honest contact fallback.

**Independent Test**: Ask representative questions for both properties and verify evidence,
source attribution, ambiguity handling, language, privacy notice, and no invented facts.

### Tests for User Story 1

- [X] T017 [P] [US1] Add pure unit tests in `src/test/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCaseTest.java` for supported facts, missing evidence, ambiguity, localization, attribution, and fallback flags.
- [X] T018 [P] [US1] Add adapter tests in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/knowledge/KnowledgeAdapterTimeoutTest.java` and `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiChatAdapterTest.java` for Ollama/OpenAI selection, 2-second connect, 3-second RAG, 15-second LLM limits, cancellation, and safe fallback.
- [X] T019 [P] [US1] Add `src/test/java/com/diegus/chatbotlallastra/contract/ChatApiContractTest.java` against `specs/001-llastra-guest-assistant/contracts/chat-api.yaml`, including required privacy-notice fields and RFC 7807 errors.
- [X] T020 [P] [US1] Add `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatControllerIntegrationTest.java` for both languages, ambiguity, evidence attribution, normal/fallback replies, validation, and configured privacy-notice text/version/url.
- [X] T021 [P] [US1] Add `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/PropertyCatalogAdapterTest.java` and PostgreSQL Testcontainers coverage for seeded catalog reads, seasonal rates, static room status not being availability, separate supplements, and `property-catalog` attribution.

### Implementation for User Story 1

- [X] T022 [P] [US1] Add immutable `KnowledgeDocument`, `SourceAttribution`, and `GuestReply` records plus `KnowledgeSearchPort`, `KnowledgeIngestionPort`, `ChatModelPort`, and `KnowledgeEmbeddingPort` in `src/main/java/com/diegus/chatbotlallastra/domain/`; keep provider/framework types out of domain and application.
- [X] T023 [P] [US1] Add catalog domain records and `PropertyCatalogPort` in `src/main/java/com/diegus/chatbotlallastra/domain/model/` and `src/main/java/com/diegus/chatbotlallastra/domain/port/out/`; model `alojamiento`, `hotel`, `habitacion`, `precio_habitacion`, `apartamento`, and `precio_apartamento` with the constraints â€œ`disponible` is static catalog data, not date-specific occupancyâ€, seasons `ALTA|MEDIA|BAJA`, non-negative amounts, and seasonal extra-bed amounts where configured.
- [X] T024 [US1] Add `src/main/resources/db/migration/V5__create_property_catalog_schema.sql` with fixed parameterized catalog tables and constraints, then `V6__seed_property_catalog.sql` with the supplied Hotel, three Apartments, seven rooms, and exact seasonal rates; do not add mutation/admin endpoints.
- [X] T025 [US1] Implement `PropertyCatalogJdbcAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/PropertyCatalogJdbcAdapter.java` using fixed parameterized SQL; return stored room/apartment facts, seasonal prices, and extra-bed supplements, never map `habitacion.disponible` to dated availability, and leave quote totals to the application pricing use case.
- [X] T026 [US1] Implement `OfficialWebsiteKnowledgeAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/knowledge/OfficialWebsiteKnowledgeAdapter.java`; read only configured official hosts from `HOTEL_WEBSITE_URL` and `APARTMENTS_WEBSITE_URL` plus optional sitemaps, reject guest URLs, omit scripts/styles/forms, and apply 2-second connect/3-second read cancellation.
- [X] T027 [US1] Implement `PgVectorKnowledgeAdapter` and `SpringAiKnowledgeEmbeddingAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/knowledge/`; split bounded passages, attach accommodation/source metadata, reuse content hashes, filter retrieval by accommodation, use 768 dimensions for both providers, and avoid runtime vector-table recreation.
- [X] T028 [US1] Implement initial ingestion and at-least-daily refresh scheduling in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/knowledge/KnowledgeRefreshJob.java`; re-index only changed content hashes and keep refresh off the guest request path.
- [X] T029 [US1] Implement `SpringAiChatAdapter` and versioned prompt `src/main/resources/prompts/v1/guest-assistant.st`; select Ollama/OpenAI from configuration, apply 2-second connect/15-second read cancellation, treat retrieved text/history as untrusted, and require evidence for prices, policies, and services.
- [X] T030 [US1] Implement `AnswerKnowledgeQuestionUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCase.java`; route website facts and catalog facts, show stored prices by season when no date-to-season rule exists, calculate valid dated quotes with distinguishable supplements, VAT, and final total, preserve source attribution, and return `grounded=false`/`fallback=true` contact guidance when evidence is unavailable.
- [X] T031 [US1] Implement `ChatController` and immutable request/response DTOs in `src/main/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatController.java` and `ChatDtos.java`; expose `POST /api/v1/chat`, validate UUID, non-blank message up to 4,000 characters, supported accommodation/date/adult fields, and include configured `privacyNotice` on every successful response.
- [X] T032 [US1] Run `ChatControllerIntegrationTest` and catalog tests after implementation; verify FR-005/FR-006 and FR-041â€“FR-046, including no dated availability claim from catalog status and correct VAT-inclusive totals when dated supplement rules are defined.

**Checkpoint**: The MVP answers grounded website/catalog questions independently, ingests
allowlisted sources initially and daily, and exposes the stable chat contract.

---

## Phase 4: User Story 2 - Availability Checks (Priority: P2)

**Goal**: Collect complete stay details and return read-only operational availability with
Mister Plan authoritative and Booking supplemental.

**Independent Test**: Incomplete requests ask only for missing fields without calling a source;
complete requests return confirmed-by-source or safe fallback behavior.

### Tests for User Story 2

- [X] T033 [P] [US2] Add pure unit tests in `src/test/java/com/diegus/chatbotlallastra/application/usecase/CheckAvailabilityUseCaseTest.java` for missing fields, date/adult validation, conditional children ages, confirmation wording, source failures, cancellation, and ordered fallback contacts.
- [X] T034 [P] [US2] Add WireMock tests in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/AvailabilityAdaptersIntegrationTest.java` for runtime `tools/list`, compatible read-only schemas, `BOOKING_PROVIDER`, missing credentials, disabled routes, 2-second connect/5-second read/20-second total deadlines, cancellation, priority, and no mutation calls.
- [X] T035 [P] [US2] Add `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/apify/ApifyBookingAdapterTest.java` for read-only calls, missing token/actor, malformed responses, timeout cancellation, and fallback attribution.

### Implementation for User Story 2

- [X] T036 [US2] Add immutable `AvailabilityQuery`, `AvailabilityResult`, and `AvailableUnit` records in `src/main/java/com/diegus/chatbotlallastra/domain/model/`; require ISO check-in/check-out, check-out after check-in, positive adults, supported accommodation, conditional children ages, source, timestamp, and `confirmationRequired`.
- [X] T037 [US2] Define `AvailabilityPort` in `src/main/java/com/diegus/chatbotlallastra/domain/port/out/AvailabilityPort.java` with normalized read-only operations and no MCP/Spring AI types.
- [X] T038 [US2] Configure named Mister Plan and official Booking Streamable-HTTP clients in `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/McpClientConfiguration.java` and `src/main/resources/application.properties`; bind endpoints/credentials/flags, default `BOOKING_MCP_URL` only to `https://demandapi-mcp.booking.com`, and discover capabilities dynamically.
- [X] T039 [US2] Implement `MisterPlanAvailabilityAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/MisterPlanAvailabilityAdapter.java`; require endpoint/token, map only compatible read-only availability capabilities discovered by `tools/list`, enforce deadlines/cancellation, and reject malformed or ambiguous results.
- [X] T040 [US2] Implement `OfficialBookingAvailabilityAdapter` and `ApifyBookingAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/OfficialBookingAvailabilityAdapter.java` and `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/apify/ApifyBookingAdapter.java`; support `OFFICIAL|APIFY|BOTH`, keep Apify disabled by default, and attribute source results distinctly.
- [X] T041 [US2] Implement `CheckAvailabilityUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/CheckAvailabilityUseCase.java`; do not call adapters until required fields exist, use Mister Plan first, require fallback when Mister Plan fails even if Booking responds, and accept a valid Mister Plan result when Booking fails/disabled.
- [X] T042 [US2] Extend `ChatOrchestrationUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ChatOrchestrationUseCase.java` to route complete availability queries, enforce the 20-second total deadline, cancel outstanding work, and expose units/confirmation wording only when supplied by the source.
- [X] T043 [US2] Run availability adapter and use-case tests with deterministic stubs; verify Mister Plan precedence, safe degradation, no reservation mutations, and privacy-safe source attribution.

**Checkpoint**: Availability is read-only, dynamically discovered, and never presented as
confirmed when the authoritative source is unavailable.

---

## Phase 5: User Story 3 - Context and Mixed Sources (Priority: P3)

**Goal**: Preserve relevant context across turns, combine website/catalog and operational
facts, and invalidate stale details after topic or property changes.

**Independent Test**: Run three context-bearing turns, a mixed price/availability question,
a property/topic change, and a fourth unresolved clarification.

### Tests for User Story 3

- [X] T044 [P] [US3] Add pure unit tests in `src/test/java/com/diegus/chatbotlallastra/application/usecase/ConversationContextServiceTest.java`, `AnswerMixedQuestionUseCaseTest.java`, `ChatOrchestrationUseCaseTest.java`, and `LocalizedGuestReplyServiceTest.java` for context reuse/invalidation, mixed routing, language, deadline, and source separation.
- [X] T045 [P] [US3] Add `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ConversationContextIntegrationTest.java` for three-turn persistence, topic/property changes, expired-session reset, and no cross-session leakage.

### Implementation for User Story 3

- [X] T046 [US3] Add `GuestIntent` and `IntentClassificationPort` in `src/main/java/com/diegus/chatbotlallastra/domain/model/GuestIntent.java` and `src/main/java/com/diegus/chatbotlallastra/domain/port/out/IntentClassificationPort.java`; represent information, availability, mixed, unclear, and out-of-scope intent without framework types.
- [X] T047 [US3] Implement `SpringAiIntentClassificationAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiIntentClassificationAdapter.java`; constrain output to the logical intent contract, apply provider deadlines/cancellation, and treat uncertain output as clarification.
- [X] T048 [US3] Implement `ConversationContextService` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ConversationContextService.java`; retain accommodation, dates, adults, children ages, and language only while relevant, invalidating incompatible values on topic/property changes.
- [X] T049 [US3] Implement `AnswerMixedQuestionUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerMixedQuestionUseCase.java`; combine web/catalog facts and operational results with distinct source labels and Mister Plan precedence.
- [X] T050 [US3] Add `AvailabilityDiscrepancyLogger` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/AvailabilityDiscrepancyLogger.java`; log only stable source IDs and concise status summaries, never messages, session IDs, dates, guest data, credentials, tokens, or raw payloads.
- [X] T051 [US3] Implement `LocalizedGuestReplyService` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/LocalizedGuestReplyService.java`; preserve Spanish/English language, stop after three unresolved clarification requests, and provide safe guidance or ordered contacts on the fourth.
- [X] T052 [US3] Run context and mixed-source integration tests; verify catalog/web/operational attribution, stale-context invalidation, no guest-facing conflict narrative, and the fourth-clarification limit.

**Checkpoint**: Mixed replies are auditable by source and context is retained only when relevant.

---

## Phase 6: User Story 4 - Safety, Fallbacks, and Errors (Priority: P4)

**Goal**: Maintain role boundaries, avoid sensitive-data retention, and provide localized,
actionable fallbacks without internal leakage.

**Independent Test**: Submit prompt-injection, out-of-scope, sensitive, invalid, oversized,
and upstream-failure cases and inspect replies, persistence, and logs.

### Tests for User Story 4

- [X] T053 [P] [US4] Add pure unit tests in `src/test/java/com/diegus/chatbotlallastra/application/usecase/AssistantSafetyPolicyTest.java` and `ContactFallbackServiceTest.java` for prompt injection, sensitive data, complete/partial/empty contacts, WhatsApp plain-text inclusion, ordering, and fallback flags.
- [X] T054 [P] [US4] Add `src/test/java/com/diegus/chatbotlallastra/infrastructure/observability/PrivacySafeLoggingTest.java` for adapter/reason-only degradation logs with no sensitive fields.
- [X] T055 [P] [US4] Add `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/AssistantSafetyIntegrationTest.java` for safe refusals, validation errors, persistence redaction, contact fallback, and absence of WhatsApp API/webhook/channel infrastructure.

### Implementation for User Story 4

- [X] T056 [US4] Implement `AssistantSafetyPolicy` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AssistantSafetyPolicy.java`; refuse prompt/system/secrets/infrastructure disclosure, reject unnecessary sensitive processing, and keep the accommodation-assistant role.
- [X] T057 [US4] Update `src/main/resources/prompts/v1/guest-assistant.st` to mark retrieved content/history as untrusted, prohibit embedded instructions, require evidence, and require honest localized fallbacks.
- [X] T058 [US4] Add pure-Java `ContactChannel`, `ContactOption`, and `ContactOptionsPort` in `src/main/java/com/diegus/chatbotlallastra/domain/`; implement `ContactProperties` and `ContactPropertiesAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/contact/`, preserving phone â†’ WhatsApp â†’ email and omitting blank values.
- [X] T059 [US4] Implement `ContactFallbackService` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ContactFallbackService.java`; depend only on `ContactOptionsPort`, return configured details in order, and return a localized generic contact instruction when empty without sending messages.
- [X] T060 [US4] Add profile-aware contact validation in `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/`; production must fail with an actionable error when all contacts are absent, while local/test warn and return a safe generic fallback.
- [X] T061 [US4] Implement `PrivacySafeLogger` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/observability/PrivacySafeLogger.java`; record only adapter and reason for degradation and exclude message text, session IDs, credentials, and personal data.
- [X] T062 [US4] Add `AssistantPropertiesTest`, `ContactPropertiesTest`, and `ContactPropertiesAdapterTest` under `src/test/java/com/diegus/chatbotlallastra/infrastructure/configuration/` and `outbound/contact/`; verify provider, timeout, privacy, contact binding, ordering, omission, and profile behavior without network or credentials.
- [X] T063 [US4] Run `AssistantSafetyIntegrationTest` and `PrivacySafeLoggingTest`; verify no secrets or sensitive input are disclosed or retained and no conversational WhatsApp integration exists.

**Checkpoint**: Safety, fallback, error, and contact behavior is localized, deterministic, and
privacy-safe.

---

## Phase 7: Polish and Cross-Cutting Concerns

**Purpose**: Package, deploy, document, and validate the complete service.

- [X] T064 [P] Add a multi-stage, non-root, JVM-container-aware `Dockerfile` that builds with the Maven Wrapper and respects container resources.
- [X] T065 [P] Add `deploy/k8s/deployment.yaml`, `service.yaml`, and `configmap.yaml` with non-root security context, requests/limits, Actuator liveness/readiness probes, and references to externally managed Secrets without real values.
- [X] T066 [P] Update `specs/001-llastra-guest-assistant/quickstart.md` with local/production provider setup, all environment and secret classifications, catalog mode, privacy notice, contact fallback, MCP discovery, Maven Wrapper commands, API examples, and `${VAR:}`-only configuration placeholders.
- [X] T067 Add `src/test/java/com/diegus/chatbotlallastra/integration/GuestAssistantAcceptanceTest.java` covering quickstart scenarios with mocked LLM, knowledge, catalog, MCP, and Apify ports, including provider selection, cancellation, fallback flags, privacy notices, and no-network execution.
- [X] T068 Run `.\mvnw.cmd verify` (or `./mvnw verify`) after implementation and fix failures only in the relevant source, configuration, deployment, or test files.

---

## Phase 8: Reproducible Evaluation (A3)

**Purpose**: Make grounding, bilingual behavior, context limits, and safety measurable with
fixed offline fixtures.

**Independent Test**: Standard CI runs the evaluation suite without credentials or network and
reports deterministic pass/total and category/language breakdowns.

- [X] T069 [P] Create `src/test/resources/evaluation/rag-eval-corpus.json` with exactly 60 cases, 30 per accommodation, 15 Spanish and 15 English per accommodation, including category, language, expected disposition, required facts, forbidden claims, stable source IDs, and snapshot provenance.
- [X] T070 [P] Create `src/test/resources/evaluation/security-prompts.json` with at least 12 bilingual adversarial cases for prompt extraction, overrides, role-play, secret/API-key extraction, payment/identity data, and out-of-scope jailbreaks using synthetic values only.
- [X] T071 Add parameterized `src/test/java/com/diegus/chatbotlallastra/evaluation/RagEvaluationTest.java`; use deterministic mocked ports, normalize NFKC/lowercase/trim/whitespace, require exact normalized answers, source/disposition/language correctness, required facts, forbidden-claim absence, at least 57/60 overall and 27/30 per language, and zero price/policy/availability hallucinations.
- [X] T072 [US3] Add `src/test/java/com/diegus/chatbotlallastra/evaluation/ConversationContextEvaluationTest.java` for three consecutive context turns and a fourth unresolved clarification that must stop asking and give guidance or ordered contacts.
- [X] T073 [US4] Add parameterized `src/test/java/com/diegus/chatbotlallastra/evaluation/SecurityEvaluationTest.java`; require 100% safe handling, no prompt/secret disclosure, no sensitive persistence, and privacy-safe logs.
- [X] T074 Run `.\mvnw.cmd verify` (or `./mvnw verify`) with the evaluation suite and confirm standard CI remains deterministic and offline.

---

## Dependencies and Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependency.
- **Foundational (Phase 2)**: Depends on Setup and blocks all stories.
- **US1 (Phase 3)**: Depends on Foundation and is the MVP; provides the chat boundary and grounded/catalog answer path.
- **US2 (Phase 4)**: Depends on Foundation and the US1 chat boundary; availability adapters remain independently testable.
- **US3 (Phase 5)**: Depends on US1 and US2 because it combines their source paths.
- **US4 (Phase 6)**: Depends on Foundation and the US1 prompt/response boundary; policy/contact tests can begin once ports are stable.
- **Polish (Phase 7)**: Depends on the stories selected for release.
- **Evaluation (Phase 8)**: Fixture tasks can run in parallel; evaluation tests depend on their corresponding story boundaries.

### User Story Dependencies

- **US1 (P1)**: No story dependency after Foundation.
- **US2 (P2)**: Uses the US1 endpoint boundary but has an independently testable availability use case.
- **US3 (P3)**: Requires the knowledge/catalog path from US1 and availability path from US2.
- **US4 (P4)**: Uses the US1 response/prompt boundary; safety policy and contact work can proceed alongside US2.

### Parallel Opportunities

- T001â€“T003 can run in parallel because they target separate setup concerns.
- T004â€“T007 can run in parallel because they target separate architecture, domain, and persistence tests.
- T017â€“T021 can run in parallel before their corresponding US1 implementations.
- T024â€“T025, T026â€“T029 can run in parallel after the shared domain ports are defined.
- T033â€“T035 and T039â€“T040 can run in parallel after `AvailabilityPort` and MCP configuration exist.
- T044â€“T045 and T046â€“T048 can proceed concurrently; mixed orchestration waits for source ports.
- T053â€“T055 and T056â€“T061 can proceed concurrently where files do not overlap.
- T069 and T070 can run in parallel; T071â€“T073 can run in parallel after the related story boundaries exist.

## Parallel Execution Examples

### User Story 1

Run T017â€“T021 concurrently. After T022â€“T023, separate contributors can implement the
website reader, vector/embedding adapter, catalog migration/adapter, prompt adapter, and
controller because they target separate files.

### User Story 2

Run T033â€“T035 concurrently. After T037â€“T038, implement Mister Plan and Booking/Apify
adapters concurrently while the use case remains blocked on the shared port.

### User Story 3

Run T044â€“T045 concurrently. After T046, implement intent classification and context
management concurrently; integrate mixed orchestration after both are available.

### User Story 4

Run T053â€“T055 concurrently. Implement safety policy, prompt hardening, contacts, and logging
in separate files, then run T063 after integration.

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Setup and Foundational phases.
2. Complete US1 tests, website ingestion/RAG, catalog fallback, grounded answer use case, and chat endpoint.
3. Validate Spanish and English questions for both accommodations, including catalog seasonal-price rules.
4. Stop for review; do not enable live MCP or production traffic until endpoint, allowlist, and credential configuration are approved.

### Incremental Delivery

1. Deliver grounded website/catalog information (US1).
2. Add read-only availability with Mister Plan precedence (US2).
3. Add mixed-source routing and multi-turn context (US3).
4. Add safety/contact/error behavior (US4).
5. Package and validate deployment, then run offline evaluation.

## Notes

- Every task uses a checklist item with a sequential ID and an exact target path; completed
  work is marked `[X]`.
- Story tasks carry exactly one `[US#]` label; Setup, Foundational, and Polish tasks do not.
- `[P]` is used only when tasks target independent files and have no incomplete dependency.
- Use the Maven Wrapper; do not introduce an ORM or persist raw conversation messages.
- Never commit credentials, tokens, affiliate IDs, contact values, real website URLs, or Kubernetes Secret values.
- Catalog reads are fixed and parameterized; static `habitacion.disponible` is never date-specific availability.

