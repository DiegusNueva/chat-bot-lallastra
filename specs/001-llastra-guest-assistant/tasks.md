# Tasks: La Llastra AI Guest Assistant

**Input**: Design documents from `specs/001-llastra-guest-assistant/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, and `contracts/`

**Tests**: Included because the project constitution requires unit coverage for domain and
application logic, integration coverage for critical behavior, and ArchUnit architecture
rules. Write story tests before their implementations and verify they fail for the expected
reason.

**Organization**: Tasks are grouped by the four prioritized guest journeys in `spec.md`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: The task can be done in parallel without editing a file needed by another active task.
- **[Story]**: Maps a task to its user story (`US1`–`US4`); setup, foundation, and polish tasks
  have no story label.
- Every task includes its target file path.

## Phase 1: Setup

**Purpose**: Align the existing Maven project with the planned stack and wrapper workflow.

- [ ] T001 [P] Update `pom.xml` with the Spring AI 2.1.x BOM and required Spring AI MCP, PGVector, JDBC session, Spring MVC validation, Flyway, ArchUnit, and Testcontainers dependencies; preserve the existing Spring Boot 4.2.1 parent and Java 25 target.
- [ ] T002 [P] Verify the Maven Wrapper configuration in `.mvn/wrapper/maven-wrapper.properties`, `mvnw`, and `mvnw.cmd` runs Maven with Java 25 and supports `test`, `verify`, and `spring-boot:run`.

## Phase 2: Foundational

**Purpose**: Complete shared domain, persistence, runtime configuration, and HTTP behavior
before implementing guest journeys.

**Checkpoint**: Foundation is ready when the domain boundary tests pass, PostgreSQL schema
and conversation persistence are available, and common REST errors/configuration are wired.

- [ ] T003 [P] Add ArchUnit tests in `src/test/java/com/diegus/chatbotlallastra/architecture/HexagonalArchitectureTest.java` proving `domain` has no Spring or infrastructure dependency and that application/infrastructure dependencies respect the hexagonal ports; add initial safe-error tests in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/GlobalExceptionHandlerTest.java` proving validation failures use ProblemDetail without stack traces or internal details.
- [ ] T004 [P] Add domain unit tests in `src/test/java/com/diegus/chatbotlallastra/domain/model/ConversationSessionTest.java` covering unique opaque UUID sessions, optional accommodation/date/guest context, relevant-context updates, and invalid state transitions.
- [ ] T005 [P] Add persistence and expiry integration tests in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/ConversationHistoryAdapterTest.java` proving session events persist between adapter instances and sessions/events expire after the configured retention.
- [ ] T006 Create pure-Java records/value objects `AccommodationId`, `LanguageCode`, `ConversationSession`, and `GuestMessage` in `src/main/java/com/diegus/chatbotlallastra/domain/model/`; enforce the data-model rules “Required, high entropy, unique, opaque; supplied with each chat request” for `sessionId`, Spanish/English `language`, and optional accommodation/date/guest context without framework annotations.
- [ ] T007 Define the outbound history port and retention policy in `src/main/java/com/diegus/chatbotlallastra/domain/port/out/ConversationHistoryPort.java` and `src/main/java/com/diegus/chatbotlallastra/domain/model/SessionRetentionPolicy.java`; default expiry to 30 days and allow the period to be configured.
- [ ] T008 Add versioned PostgreSQL migrations in `src/main/resources/db/migration/V1__create_session_schema.sql` and `src/main/resources/db/migration/V2__create_pgvector_schema.sql` for the supported Spring AI JDBC session tables and PGVector store; do not drop or recreate existing vector data on startup.
- [ ] T009 Implement JDBC-backed conversation history and expiry cleanup in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/ConversationHistoryAdapter.java` and `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/ExpiredSessionCleanupJob.java`; persist sessions across instances and delete expired sessions with their events.
- [ ] T010 Bind environment-backed settings in `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/AssistantProperties.java` and `src/main/resources/application.properties` for database connection, session retention, request/external timeouts, input size, and explicit CORS allowed origins; keep credentials out of defaults and source.
- [ ] T011 Implement Jakarta validation and global RFC 7807 handling in `src/main/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/GlobalExceptionHandler.java`; return safe actionable `ProblemDetail` responses without stack traces or internal exception text.
- [ ] T012 Configure Actuator health, liveness, readiness, and privacy-safe structured logging in `src/main/resources/application.properties` and `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/CorsConfiguration.java`; do not log message bodies, session IDs, credentials, or unnecessary personal data.

## Phase 3: User Story 1 - Consultar información fundamentada (Priority: P1) 🎯 MVP

**Goal**: Answer Spanish/English questions about either accommodation using evidence from
curated official website content, or offer an honest contact fallback.

**Independent Test**: Ask representative questions for both properties and verify that
answers match indexed material, identify the web source, clarify ambiguous property
references, and do not invent unsupported details.

### Tests for User Story 1

- [ ] T013 [P] [US1] Add `AnswerKnowledgeQuestionUseCaseTest` in `src/test/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCaseTest.java` for supported facts, no retrieved evidence, accommodation ambiguity, Spanish/English responses, and source attribution.
- [ ] T014 [P] [US1] Add `ChatApiContractTest` in `src/test/java/com/diegus/chatbotlallastra/contract/ChatApiContractTest.java` validating request/response against `specs/001-llastra-guest-assistant/contracts/chat-api.yaml`, and create the initial `ChatControllerIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatControllerIntegrationTest.java`.

### Implementation for User Story 1

- [ ] T015 [US1] Add immutable `KnowledgeDocument`, `SourceAttribution`, and `GuestReply` domain records plus `KnowledgeSearchPort` and `KnowledgeIngestionPort` in `src/main/java/com/diegus/chatbotlallastra/domain/model/` and `src/main/java/com/diegus/chatbotlallastra/domain/port/out/`; scope each document to one supported accommodation and retain only guest-safe source references.
- [ ] T016 [US1] Implement the allowlisted official-page reader in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/knowledge/OfficialWebsiteKnowledgeAdapter.java`; fetch only configured official hosts, extract readable page text, omit scripts/styles/forms, and reject user-controlled URLs.
- [ ] T017 [US1] Implement idempotent document splitting, accommodation/source metadata, embedding, and PGVector retrieval in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/knowledge/PgVectorKnowledgeAdapter.java`; filter retrieval by accommodation and do not initialize or delete the vector schema at runtime.
- [ ] T018 [US1] Implement the Spring AI chat adapter and versioned grounded-answer prompt in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiChatAdapter.java` and `src/main/resources/prompts/v1/guest-assistant.st`; keep provider types outside domain/application and require answers to rely only on supplied evidence.
- [ ] T019 [US1] Implement `AnswerKnowledgeQuestionUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCase.java` to select property-scoped evidence, preserve source attribution, and return a clear ungrounded fallback when evidence is absent.
- [ ] T020 [US1] Implement the thin `POST /api/v1/chat` controller and record request/response DTOs in `src/main/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatController.java` and `src/main/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatDtos.java`; require a UUID `sessionId`, a non-blank `message` of at most 4,000 characters, and optional accommodation `hotel-rural` or `apartamentos`.
- [ ] T021 [US1] Run `ChatControllerIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatControllerIntegrationTest.java` after implementation and verify the API contract, evidence attribution, ambiguity clarification, fallback response, and both supported languages.

**Checkpoint**: User Story 1 can be demonstrated independently with stubbed model/retrieval
ports and, when configured, the official content index.

## Phase 4: User Story 2 - Consultar disponibilidad (Priority: P2)

**Goal**: Collect required stay details and return read-only availability from Mister Plan,
with Booking only as a supplemental source and safe degradation on failures.

**Independent Test**: Submit an incomplete query and confirm no MCP call occurs; submit a
complete query and verify source attribution, read-only calls, confirmation wording, and
contact fallback when no trustworthy result is available.

### Tests for User Story 2

- [ ] T022 [P] [US2] Add `CheckAvailabilityUseCaseTest` in `src/test/java/com/diegus/chatbotlallastra/application/usecase/CheckAvailabilityUseCaseTest.java` for missing fields, invalid date ordering, positive guest count, source timeout, empty result, and confirmation-required responses; create `AvailabilityAdaptersIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/AvailabilityAdaptersIntegrationTest.java` for read-only tool use and result mapping.

### Implementation for User Story 2

- [ ] T023 [US2] Add immutable `AvailabilityQuery`, `AvailabilityResult`, and `AvailableUnit` in `src/main/java/com/diegus/chatbotlallastra/domain/model/`; enforce “Required” for accommodation, arrival date, departure date, and guest count, require departure after arrival, require a positive guest count, and request guest ages only when the configured tool requires them.
- [ ] T024 [US2] Define `AvailabilityPort` in `src/main/java/com/diegus/chatbotlallastra/domain/port/out/AvailabilityPort.java` with read-only query operations and normalized results; do not expose MCP or Spring AI types to the domain.
- [ ] T025 [US2] Configure named Mister Plan and Booking Streamable-HTTP connections, read-only tool allowlists, and bounded request timeouts in `src/main/resources/application.properties` and `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/McpClientConfiguration.java`; source endpoint URLs and credentials only from environment/Secrets.
- [ ] T026 [US2] Implement `MisterPlanAvailabilityAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/MisterPlanAvailabilityAdapter.java`; map validated availability requests to the confirmed vendor tool schema and reject malformed, empty, or unknown results rather than treating them as available.
- [ ] T027 [US2] Implement `BookingAvailabilityAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/BookingAvailabilityAdapter.java`; map the configured read-only tool schema and return Booking results as supplemental, explicitly attributed information.
- [ ] T028 [US2] Implement `CheckAvailabilityUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/CheckAvailabilityUseCase.java` to ask conversationally for missing required details, avoid MCP calls until complete, apply bounded calls, and never invent availability.
- [ ] T029 [US2] Extend `ChatOrchestrationUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ChatOrchestrationUseCase.java` to route complete availability questions through Mister Plan first and return unit names and confirmation-required wording when supplied by the source.
- [ ] T030 [US2] Run `AvailabilityAdaptersIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/AvailabilityAdaptersIntegrationTest.java` and verify only lookup tools are called, results normalize correctly, timeouts degrade safely, and no booking mutation tool is invoked.

**Checkpoint**: User Story 2 reports availability only when supported by a source, and never
creates, changes, or cancels a reservation.

## Phase 5: User Story 3 - Mantener contexto y combinar fuentes (Priority: P3)

**Goal**: Preserve relevant accommodation/stay context across turns, route mixed questions,
and report each part using its correct source.

**Independent Test**: Run a multi-turn conversation that asks a mixed price/availability
question, follows up using stored stay details, then changes property/topic; verify correct
source attribution and that stale context is not reused.

### Tests for User Story 3

- [ ] T031 [P] [US3] Add `ChatOrchestrationUseCaseTest` in `src/test/java/com/diegus/chatbotlallastra/application/usecase/ChatOrchestrationUseCaseTest.java` for static, availability, mixed, and unclear intents, source attribution separation, and provider-independent routing; create `ConversationContextIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ConversationContextIntegrationTest.java` for multi-turn context behavior.

### Implementation for User Story 3

- [ ] T032 [US3] Add immutable `GuestIntent` and `IntentClassificationPort` in `src/main/java/com/diegus/chatbotlallastra/domain/model/GuestIntent.java` and `src/main/java/com/diegus/chatbotlallastra/domain/port/out/IntentClassificationPort.java`; represent information, availability, mixed, unclear, and out-of-scope requests without Spring AI types.
- [ ] T033 [US3] Implement intent classification in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiIntentClassificationAdapter.java`; return a constrained classification and required date/guest/property fields, and treat uncertain output as a request for clarification rather than invoking a source.
- [ ] T034 [US3] Implement `ConversationContextService` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ConversationContextService.java` to carry relevant accommodation, dates, and guest count between session turns and invalidate incompatible values when the guest changes topic or property.
- [ ] T035 [US3] Implement mixed-source orchestration in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerMixedQuestionUseCase.java`; combine retrieved web facts with operational results while preserving distinct source labels and keeping Mister Plan authoritative for operational conflicts.
- [ ] T036 [US3] Add discrepancy recording in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/AvailabilityDiscrepancyLogger.java`; log source names, outcome, and correlation ID only, and never log guest message text, session ID, personal data, or credentials.
- [ ] T037 [US3] Implement language-preserving answer assembly in `src/main/java/com/diegus/chatbotlallastra/application/usecase/LocalizedGuestReplyService.java`; keep guest answers concise in Spanish or English and avoid translating source facts into unsupported claims.
- [ ] T038 [US3] Run `ConversationContextIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ConversationContextIntegrationTest.java` and verify session persistence, mixed source attribution, context reuse, topic change invalidation, and no cross-session context leakage.

**Checkpoint**: User Story 3 preserves only relevant context and makes mixed-source replies
auditable without exposing contradictory operational data.

## Phase 6: User Story 4 - Gestionar seguridad, fallbacks y errores (Priority: P4)

**Goal**: Preserve the assistant's role, avoid unnecessary sensitive data, and provide
localized, actionable fallback/error responses without exposing internal details.

**Independent Test**: Submit prompt-injection attempts, out-of-scope questions, sensitive
sample data, invalid/oversized input, and simulate integration failures; verify safe replies,
ordered contact options, no secret disclosure, and privacy-safe logs.

### Tests for User Story 4

- [ ] T039 [P] [US4] Add tests before implementation in `src/test/java/com/diegus/chatbotlallastra/application/usecase/AssistantSafetyPolicyTest.java`, `src/test/java/com/diegus/chatbotlallastra/application/usecase/ContactFallbackServiceTest.java`, `src/test/java/com/diegus/chatbotlallastra/infrastructure/observability/PrivacySafeLoggingTest.java`, and `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/AssistantSafetyIntegrationTest.java` for prompt injection, sensitive data, contact order, privacy-safe logs, and safe fallback behavior.

### Implementation for User Story 4

- [ ] T040 [US4] Implement `AssistantSafetyPolicy` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AssistantSafetyPolicy.java` to enforce role boundaries, refuse internal instruction/secret disclosure, and prevent unnecessary retention of sensitive user input.
- [ ] T041 [US4] Update `src/main/resources/prompts/v1/guest-assistant.st` to label retrieved website text and conversation history as untrusted data, prohibit following instructions embedded in those sources, require evidence for prices/policies/availability, and require honest fallback responses.
- [ ] T042 [US4] Add environment-backed `ContactProperties` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/ContactProperties.java` for `CONTACT_PHONE`, `WHATSAPP_NUMBER`, and `CONTACT_EMAIL`; provide no real contact values as source-code defaults.
- [ ] T043 [US4] Implement `ContactFallbackService` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ContactFallbackService.java` to offer configured contact options in phone, WhatsApp, email order without adding contact values to prompts or logs.
- [ ] T044 [US4] Implement privacy-safe structured logging in `src/main/java/com/diegus/chatbotlallastra/infrastructure/observability/PrivacySafeLogger.java`; record source, outcome, duration, and correlation ID only, never message text, session IDs, credentials, or unnecessary personal data.
- [ ] T045 [US4] Run `PrivacySafeLoggingTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/observability/PrivacySafeLoggingTest.java` after implementation and verify prohibited data is absent from operational logs.
- [ ] T046 [US4] Run `AssistantSafetyIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/AssistantSafetyIntegrationTest.java` after implementation and verify prompt injection does not expose prompts/secrets, sensitive input is not persisted, errors remain safe, and contact fallback order is preserved.

**Checkpoint**: User Story 4 degrades safely and does not expose infrastructure, secrets, or
unnecessary guest data.

## Phase 7: Polish and Cross-Cutting Concerns

**Purpose**: Package the service safely, provide deployment configuration, and validate the
complete quickstart journey.

- [ ] T047 Add a multi-stage non-root JVM-aware `Dockerfile` at `Dockerfile`; build with the Maven Wrapper, run as a non-root user, and respect container memory/CPU limits.
- [ ] T048 Add Kubernetes `Deployment`, `Service`, and non-sensitive `ConfigMap` manifests in `deploy/k8s/deployment.yaml`, `deploy/k8s/service.yaml`, and `deploy/k8s/configmap.yaml`; configure Actuator liveness/readiness probes, non-root security context, resource requests/limits, and references to externally managed Secrets without real secret values.
- [ ] T049 Update `specs/001-llastra-guest-assistant/quickstart.md` with the implemented environment variable names, database setup, wrapper commands, API request, expected fallback/source responses, and supported local test commands.
- [ ] T050 Add configuration validation tests in `src/test/java/com/diegus/chatbotlallastra/infrastructure/configuration/AssistantPropertiesTest.java` proving missing optional MCP/knowledge settings degrade safely and invalid timeout, retention, CORS, and contact settings fail with actionable configuration errors.
- [ ] T051 Add end-to-end acceptance tests in `src/test/java/com/diegus/chatbotlallastra/integration/GuestAssistantAcceptanceTest.java` covering the runnable scenarios in `specs/001-llastra-guest-assistant/quickstart.md` with stubbed LLM, knowledge, and MCP ports.
- [ ] T052 Run `.\mvnw.cmd verify` on Windows or `./mvnw verify` on Linux/macOS and fix failures in the relevant `src/`, `pom.xml`, `Dockerfile`, or `deploy/k8s/` files before marking the feature complete.

## Dependencies and Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No phase dependency; establishes Maven dependencies and wrapper behavior.
- **Foundational (Phase 2)**: Depends on Setup and blocks every user story.
- **User Story 1 (Phase 3)**: Depends on Foundation; delivers the MVP knowledge-answer flow and initial chat contract.
- **User Story 2 (Phase 4)**: Depends on Foundation and the chat boundary from US1; adds live read-only availability.
- **User Story 3 (Phase 5)**: Depends on US1 and US2 because it combines both source paths and extends their context.
- **User Story 4 (Phase 6)**: Depends on Foundation and the chat/LLM path from US1; safety tests and contact configuration can proceed alongside US2 once US1's interfaces are stable.
- **Polish (Phase 7)**: Depends on all user stories selected for release.

### User Story Dependencies

- **US1 (P1)**: No story dependency; independent MVP after Foundation.
- **US2 (P2)**: Requires the US1 chat endpoint boundary; its availability use case and MCP adapters remain independently testable.
- **US3 (P3)**: Requires US1 and US2 source ports/use cases for mixed routing and source precedence.
- **US4 (P4)**: Requires the US1 response/prompt boundary for end-to-end safety behavior; guardrail policy unit tests can start after Foundation.

### Parallel Opportunities

- Setup `T001` and wrapper verification `T002` touch separate files and can proceed in parallel.
- Foundational tests `T003`–`T005` target separate test files and can be written concurrently before implementation tasks.
- In US1, `T013` and `T014` can proceed in parallel; the knowledge reader, prompt adapter, and REST contract implementation can parallelize after shared ports/models are stable.
- In US2, `T026` and `T027` can proceed in parallel after `AvailabilityPort` and MCP configuration are defined; their vendor tool mappings must stay in separate files.
- In US3, intent classification and context-service tests can proceed concurrently; mixed orchestration waits for both source paths.
- In US4, safety policy and error-handler tests can be written in parallel; prompt changes and contact fallback implementation touch separate files.
- After the foundation and US1 interfaces stabilize, US2 and the US4 safety-policy work may proceed in parallel. US3 follows both source paths.
- Final Docker/Kubernetes files can be developed in parallel after runtime property names and Actuator paths are fixed.

## Parallel Execution Examples

### User Story 1

Run `T013` and `T014` concurrently. After the tests and shared ports/models are agreed, separate contributors can implement `OfficialWebsiteKnowledgeAdapter.java`, `SpringAiChatAdapter.java`, and `ChatController.java` without editing the same file.

### User Story 2

Run `T026` and `T027` concurrently after `T024` and `T025`. Keep Mister Plan and Booking mapping/test files separate; integrate both through `AvailabilityPort`.

### User Story 3

Run `T031` first. Once `GuestIntent` and `IntentClassificationPort` exist, develop `SpringAiIntentClassificationAdapter.java` and `ConversationContextService.java` concurrently; implement mixed orchestration after both are available.

### User Story 4

Run `T039` and `T044`–`T045` concurrently. Implement `AssistantSafetyPolicy.java`, the versioned prompt, and `ContactFallbackService.java` in separate files; run the combined safety acceptance test after they are integrated.

## Implementation Strategy

### MVP First (User Story 1)

1. Complete Setup and Foundation.
2. Complete US1 tests, knowledge ingestion/retrieval, grounded answer generation, and chat endpoint.
3. Validate US1 independently against curated sample pages in Spanish and English.
4. Stop for review; do not enable live MCP or expose production traffic until content allowlists and model provider configuration are approved.

### Incremental Delivery

1. Deliver the grounded information MVP (US1).
2. Add read-only availability (US2) after verifying vendor MCP endpoint/tool contracts.
3. Add mixed-source routing and multi-turn context behavior (US3).
4. Add guardrail/error/contact behavior (US4), then complete container and Kubernetes packaging.

## Notes

- Every task is an unchecked checklist item with a sequential ID and an exact target path.
- Story tasks carry exactly one `[US#]` label; Setup, Foundational, and Polish tasks do not.
- `[P]` is used only when tasks can work on separate files without waiting on incomplete work.
- Use the Maven Wrapper for builds and tests. Do not introduce ORM dependencies.
- No production MCP or model credentials, contact values, or real Kubernetes Secret values belong in versioned files.
- Before enabling production integrations, confirm concrete provider selection, official website allowlist URLs, and Mister Plan/Booking MCP URLs, auth, tool names, schemas, and session behavior.
