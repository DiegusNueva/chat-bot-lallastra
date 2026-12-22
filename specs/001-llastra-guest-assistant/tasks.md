# Tasks: La Llastra AI Guest Assistant

**Input**: Design documents from `specs/001-llastra-guest-assistant/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, and `contracts/`

**Tests**: Every piece of domain logic and every application use case MUST have a dedicated
JUnit 5 unit test using mocks for ports/dependencies as appropriate and without loading the
Spring application context. Integration tests are complementary and MUST NOT replace these
unit tests. ArchUnit tests enforce architecture rules. Write story tests before their
implementations and verify they fail for the expected reason.

**Organization**: Tasks are grouped by the four prioritized guest journeys in `spec.md`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: The task can be done in parallel without editing a file needed by another active task.
- **[Story]**: Maps a task to its user story (`US1`–`US4`); setup, foundation, and polish tasks
  have no story label.
- Every task includes its target file path.

## Phase 1: Setup

**Purpose**: Align the existing Maven project with the planned stack and wrapper workflow.

- [X] T001 [P] Update `pom.xml` with the Spring AI 2.1.x BOM, `spring-ai-starter-model-openai`, `spring-ai-starter-model-ollama`, WireMock (test scope), and required Spring AI MCP, PGVector, JDBC, Spring MVC validation, Flyway, ArchUnit, and Testcontainers dependencies; use a minimal-context JDBC adapter rather than the Spring AI append-only conversation event store, preserve the existing Spring Boot 4.2.1 parent and Java 25 target, and configure explicit provider selection so both model starters do not create ambiguous active model beans.
- [X] T002 [P] Verify the Maven Wrapper configuration in `.mvn/wrapper/maven-wrapper.properties`, `mvnw`, and `mvnw.cmd` runs Maven with Java 25 and supports `test`, `verify`, and `spring-boot:run`.

## Phase 2: Foundational

**Purpose**: Complete shared domain, persistence, runtime configuration, and HTTP behavior
before implementing guest journeys.

**Checkpoint**: Foundation is ready when the domain boundary tests pass, PostgreSQL schema
and conversation persistence are available, and common REST errors/configuration are wired.

- [X] T003 [P] Add ArchUnit tests in `src/test/java/com/diegus/chatbotlallastra/architecture/HexagonalArchitectureTest.java` proving domain/application have no Spring or infrastructure dependencies, do not depend on `ContactProperties`, and layer dependencies respect hexagonal ports; scan all production classes and fail for any field annotated with `@Autowired`, `jakarta.inject.Inject`, or `jakarta.annotation.Resource` (also cover equivalent `javax` annotations if present), thereby enforcing constructor-only injection. Verify no WhatsApp outbound/channel adapter or inbound webhook handler is present. Add REST advice/error tests in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/GlobalExceptionHandlerTest.java` proving an inbound REST `@RestControllerAdvice` exists and validation/unexpected errors return RFC 7807 `ProblemDetail` as `application/problem+json`, with no stack traces, exception messages/class names, secrets, or sensitive details.
- [X] T004 [P] Add pure-Java domain unit tests without a Spring context in `src/test/java/com/diegus/chatbotlallastra/domain/model/ConversationSessionTest.java` and `src/test/java/com/diegus/chatbotlallastra/domain/model/SessionRetentionPolicyTest.java`; cover unique opaque UUID sessions, optional accommodation/date/adults/children-age context, relevant-context updates, invalid state transitions, and fixed 30-day sliding-expiry boundaries using a controllable `Clock`.
- [X] T005 [P] Add persistence and sliding-expiry integration tests in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/ConversationHistoryAdapterTest.java` using a controllable `Clock`; verify session state persists between adapter instances, a `lastActivityAt` exactly 30 days old or newer keeps the session available, a timestamp older than 30 days causes scheduled cleanup to delete its state, reusing an expired `sessionId` returns a new empty context even before cleanup runs, and no secret/API key or unnecessary sensitive data is persisted.
- [X] T006 Create pure-Java records/value objects `AccommodationId`, `LanguageCode`, `ConversationSession`, and `GuestMessage` in `src/main/java/com/diegus/chatbotlallastra/domain/model/`; enforce the data-model rules “Required, high entropy, unique, opaque; supplied with each chat request” for `sessionId`, Spanish/English `language`, and optional accommodation/date/adults/children-age context without framework annotations.
- [X] T007 Define the outbound history port and fixed 30-day sliding retention policy in `src/main/java/com/diegus/chatbotlallastra/domain/port/out/ConversationHistoryPort.java` and `src/main/java/com/diegus/chatbotlallastra/domain/model/SessionRetentionPolicy.java`; calculate expiry from `lastActivityAt`, refresh it on every interaction, and make data for an expired `sessionId` unavailable so reuse starts with an empty context.
- [X] T008 Add versioned PostgreSQL migrations in `src/main/resources/db/migration/V1__create_session_schema.sql` and `src/main/resources/db/migration/V2__create_pgvector_schema.sql` for minimal session-context/source-audit tables with `last_activity_at`, expiry indexing, and the PGVector store; do not create raw-message event storage or drop/recreate existing vector data on startup.
- [X] T009 Implement minimal JDBC-backed session context and sliding expiry in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/ConversationHistoryAdapter.java` and `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/ExpiredSessionCleanupJob.java`; update `lastActivityAt` on every interaction, reject/clear context after more than 30 days of inactivity, run cleanup at least daily and delete related records, make an expired-ID reuse start empty, and persist only necessary context/source audit data—never secrets, API keys, or unnecessary sensitive personal data.
- [X] T010 Bind environment-backed settings in `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/AssistantProperties.java`, `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/AiProviderConfiguration.java`, `src/main/resources/application.properties`, `src/main/resources/application-local.properties`, and `src/main/resources/application-prod.properties` for database/session settings (with a fixed 30-day retention, not an independently configurable value), input size, CORS, AI provider selection, MCP/Booking/Apify enablement and credentials, website/sitemap sources, timeout defaults, and privacy-notice metadata. Bind `PRIVACY_NOTICE_TEXT`, `PRIVACY_NOTICE_VERSION`, and `PRIVACY_NOTICE_URL` from environment-backed settings; require non-empty text/version and a valid absolute URL for the API response, and fail startup on missing/invalid values. Bind `MISTERPLAN_MCP_URL`, secret `MISTERPLAN_MCP_TOKEN`, `MISTERPLAN_MCP_ENABLED` (off in local/test without token); `BOOKING_MCP_URL` (default to the official endpoint), secret `BOOKING_API_KEY`, secret/config `BOOKING_AFFILIATE_ID`, `BOOKING_MCP_ENABLED`, `BOOKING_PROVIDER=OFFICIAL|APIFY|BOTH`; secret `APIFY_API_TOKEN`, configuration `APIFY_BOOKING_ACTOR_ID`, `APIFY_ENABLED=false`, optional `APIFY_BOOKING_BASE_URL`; `HOTEL_WEBSITE_URL`, `APARTMENTS_WEBSITE_URL`, optional `HOTEL_SITEMAP_URL` and `APARTMENTS_SITEMAP_URL`. Use `${VAR:}` placeholders in examples. `BOOKING_MCP_URL` defaults to `https://demandapi-mcp.booking.com` and may be overridden per environment; this public official endpoint is the only endpoint permitted as a code default. Configure all other integration endpoints externally. Never include credentials, tokens, API keys, or provider tool schemas in code. Preserve C1 timeout defaults. Contact settings remain owned exclusively by `ContactProperties`.
- [X] T011 Implement Jakarta validation and global error handling with `@RestControllerAdvice` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/GlobalExceptionHandler.java`; return actionable RFC 7807 `ProblemDetail` responses with `application/problem+json`, never exposing stack traces, exception messages/class names, secrets, or other internal details.
- [X] T012 Configure Actuator health, liveness, readiness, and privacy-safe structured logging in `src/main/resources/application.properties` and `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/CorsConfiguration.java`; do not log message bodies, session IDs, credentials, or unnecessary personal data.

## Phase 3: User Story 1 - Grounded Information (Priority: P1) 🎯 MVP

**Goal**: Answer Spanish/English questions about either accommodation using evidence from
curated official website content, or offer an honest contact fallback.

**Independent Test**: Ask representative questions for both properties and verify that
answers match indexed material, identify the web source, clarify ambiguous property
references, and do not invent unsupported details.

### Tests for User Story 1

- [X] T013 [P] [US1] Add `AnswerKnowledgeQuestionUseCaseTest` in `src/test/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCaseTest.java`, `KnowledgeAdapterTimeoutTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/knowledge/KnowledgeAdapterTimeoutTest.java`, and `SpringAiChatAdapterTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiChatAdapterTest.java` for supported facts, no evidence, ambiguity, localization, attribution, both providers, 2-second connect and 3-second RAG/15-second LLM read limits, and delayed responses exceeding each limit; unit tests use mocked model adapters without a Spring context, real API keys, or network access, and verify active cancellation and safe fallback flags/contact behavior.
- [X] T014 [P] [US1] Add `ChatApiContractTest` in `src/test/java/com/diegus/chatbotlallastra/contract/ChatApiContractTest.java` validating request/response against `specs/001-llastra-guest-assistant/contracts/chat-api.yaml`, including required `privacyNotice.text`, `privacyNotice.version`, and `privacyNotice.url`; create the initial `ChatControllerIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatControllerIntegrationTest.java`.

### Implementation for User Story 1

- [X] T015 [US1] Add immutable `KnowledgeDocument`, `SourceAttribution`, and `GuestReply` domain records plus `KnowledgeSearchPort`, `KnowledgeIngestionPort`, `ChatModelPort`, and `KnowledgeEmbeddingPort` in `src/main/java/com/diegus/chatbotlallastra/domain/model/` and `src/main/java/com/diegus/chatbotlallastra/domain/port/out/`; represent source attribution distinctly as `WEB`, `MISTER_PLAN`, `BOOKING_OFFICIAL`, `BOOKING_APIFY`, or `FALLBACK`, keep all records/ports free of Spring AI/provider types, scope each document to one supported accommodation, and retain only guest-safe source references.
- [X] T016 [US1] Implement the allowlisted official-page reader in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/knowledge/OfficialWebsiteKnowledgeAdapter.java`; load hotel/apartments pages from `HOTEL_WEBSITE_URL` and `APARTMENTS_WEBSITE_URL` and optional sitemap URLs through environment-backed properties, fetch only configured official hosts, enforce 2-second connect and 3-second read timeouts using Spring-native client support with active cancellation, extract readable page text, omit scripts/styles/forms, and reject user-controlled URLs.
- [X] T017 [US1] Implement idempotent document splitting, accommodation/source metadata, and PGVector retrieval in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/knowledge/PgVectorKnowledgeAdapter.java`; implement the Spring AI `EmbeddingModel` adapter for `KnowledgeEmbeddingPort` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/knowledge/SpringAiKnowledgeEmbeddingAdapter.java`, select the configured Ollama/OpenAI model, enforce RAG deadlines with cancellation, filter by accommodation, and do not initialize or delete the vector schema at runtime.
- [X] T018 [US1] Implement the Spring AI `ChatModelPort` adapter and versioned grounded-answer prompt in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiChatAdapter.java` and `src/main/resources/prompts/v1/guest-assistant.st`; select the configured Ollama/OpenAI model, enforce 2-second connect and 15-second read timeouts using Spring-native client support with active cancellation, keep provider types outside domain/application, and require answers to rely only on supplied evidence.
- [X] T019 [US1] Implement `AnswerKnowledgeQuestionUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCase.java` to select property-scoped evidence, preserve source attribution, and return a contact fallback with `grounded=false` and `fallback=true` on missing evidence or RAG/LLM failure.
- [X] T020 [US1] Implement the thin `POST /api/v1/chat` controller and record request/response DTOs in `src/main/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatController.java` and `src/main/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatDtos.java`, using constructor injection only; require a UUID `sessionId`, a non-blank `message` of at most 4,000 characters, optional accommodation `hotel-rural` or `apartamentos`, and a `privacyNotice` response object populated from configured `AssistantProperties` in every successful response.
- [X] T021 [US1] Run `ChatControllerIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatControllerIntegrationTest.java` after implementation and verify the API contract, evidence attribution, ambiguity clarification, fallback response, both supported languages, and configured privacy-notice text/version/URL on normal and fallback responses. Also verify representative validation/unexpected errors returned by `@RestControllerAdvice` as RFC 7807 `ProblemDetail` without stack traces, internal exception details, secrets, or sensitive data.

**Checkpoint**: User Story 1 can be demonstrated independently with stubbed model/retrieval
ports and, when configured, the official content index.

## Phase 4: User Story 2 - Availability Checks (Priority: P2)

**Goal**: Collect required stay details and return read-only availability from Mister Plan,
with Booking only as a supplemental source and safe degradation on failures.

**Independent Test**: Submit an incomplete query and confirm no MCP call occurs; submit a
complete query and verify source attribution, read-only calls, confirmation wording, and
contact fallback when no trustworthy result is available.

### Tests for User Story 2

- [X] T022 [P] [US2] Add `CheckAvailabilityUseCaseTest` in `src/test/java/com/diegus/chatbotlallastra/application/usecase/CheckAvailabilityUseCaseTest.java` for missing fields, invalid dates/adult count, conditional `childrenAges`, distinguish Mister Plan failure/timeout from Booking-only failure, cancellation, `grounded=false`/`fallback=true`, contact order, and confirmation-required responses; use WireMock in `AvailabilityAdaptersIntegrationTest` at `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/AvailabilityAdaptersIntegrationTest.java` to simulate runtime `tools/list` discovery and generated schemas, `BOOKING_PROVIDER` source selection, read-only mapping, schema mismatch, absent credentials, disabled routes, 2-second connect/5-second read limits, timeout cancellation, Mister Plan/Booking priority and controlled fallback, and no mutation calls, and add `ApifyBookingAdapterTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/apify/ApifyBookingAdapterTest.java` for read-only calls, missing token, disabled actor, malformed actor response, timeout cancellation, and fallback attribution.

### Implementation for User Story 2

- [X] T023 [US2] Add immutable `AvailabilityQuery`, `AvailabilityResult`, and `AvailableUnit` in `src/main/java/com/diegus/chatbotlallastra/domain/model/`; model required `checkIn`, `checkOut`, positive `adults`, and `accommodationType` (`hotel-rural` or `apartamentos`), validate check-out after check-in, include `childrenAges` only when the selected capability requires it, and distinguish Mister Plan, official Booking, and Apify source attribution.
- [X] T024 [US2] Define `AvailabilityPort` in `src/main/java/com/diegus/chatbotlallastra/domain/port/out/AvailabilityPort.java` with read-only query operations and normalized results; do not expose MCP or Spring AI types to the domain.
- [X] T025 [US2] Configure named Mister Plan and official Booking Streamable-HTTP connections in `src/main/resources/application.properties` and `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/McpClientConfiguration.java`; bind URLs, credentials, enable flags, and `BOOKING_PROVIDER`, discover tools dynamically with `tools/list`, map only compatible read-only availability capabilities, enforce 2-second connect/5-second MCP read/20-second total chat deadlines with cancellation, and do not hardcode credentials, tokens, provider tool names, or tool schemas in code. The public official Booking MCP endpoint `https://demandapi-mcp.booking.com` is explicitly permitted as the safe default configuration value for `BOOKING_MCP_URL`, which remains overrideable through its environment variable.
- [X] T026 [US2] Implement `MisterPlanAvailabilityAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/MisterPlanAvailabilityAdapter.java`; require configured endpoint and token before enabling, discover and map read-only availability capability dynamically, enforce MCP deadlines and cancellation, and reject absent, malformed, incompatible, or unknown results instead of treating them as available.
- [X] T027 [US2] Implement independent `OfficialBookingAvailabilityAdapter` and `ApifyBookingAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/OfficialBookingAvailabilityAdapter.java` and `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/apify/ApifyBookingAdapter.java`, both behind `AvailabilityPort`; apply `BOOKING_PROVIDER=OFFICIAL|APIFY|BOTH`, keep Apify disabled by default, require credentials/configuration only when enabled, enforce 2-second connect/5-second read/20-second total deadlines with cancellation, perform read-only lookups, and attribute source results distinctly.
- [X] T028 [US2] Implement `CheckAvailabilityUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/CheckAvailabilityUseCase.java` to ask conversationally for missing required details, avoid MCP/Apify calls until complete, return an unconfirmed-availability fallback with `grounded=false` and `fallback=true` when Mister Plan fails/times out even if Booking/Apify responds, and use valid Mister Plan results normally when only Booking/Apify fails or is disabled.
- [X] T029 [US2] Extend `ChatOrchestrationUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ChatOrchestrationUseCase.java` to route complete availability questions through Mister Plan first, select Booking official/Apify sources according to configuration, enforce the 20-second total deadline across the chat use case, cancel outstanding calls at expiry, and return unit names and confirmation-required wording only when supplied by the source.
- [X] T030 [US2] Run `AvailabilityAdaptersIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/AvailabilityAdaptersIntegrationTest.java` and `ApifyBookingAdapterTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/apify/ApifyBookingAdapterTest.java` with deterministic WireMock/stubs and no real credentials/network; verify runtime discovery/read-only mapping, contradictory Booking/Apify results lose to Mister Plan, the discrepancy log contains only stable source IDs and a concise status summary without secrets/tokens/PII, Booking failure/disablement does not block a valid Mister Plan result, Mister Plan failure/5-second timeout plus a successful Booking result produces controlled fallback rather than confirmed availability, timeouts cancel, and no mutation tool is invoked.

**Checkpoint**: User Story 2 reports availability only when supported by a source, and never
creates, changes, or cancels a reservation.

## Phase 5: User Story 3 - Context and Mixed Sources (Priority: P3)

**Goal**: Preserve relevant accommodation/stay context across turns, route mixed questions,
and report each part using its correct source.

**Independent Test**: Run a multi-turn conversation that asks a mixed price/availability
question, follows up using stored stay details, then changes property/topic; verify correct
source attribution and that stale context is not reused.

### Tests for User Story 3

- [X] T031 [P] [US3] Add dedicated pure unit tests with mocked ports/dependencies and no Spring context in `src/test/java/com/diegus/chatbotlallastra/application/usecase/ChatOrchestrationUseCaseTest.java`, `src/test/java/com/diegus/chatbotlallastra/application/usecase/ConversationContextServiceTest.java`, `src/test/java/com/diegus/chatbotlallastra/application/usecase/AnswerMixedQuestionUseCaseTest.java`, and `src/test/java/com/diegus/chatbotlallastra/application/usecase/LocalizedGuestReplyServiceTest.java`. Cover the three named services/use cases independently, as well as deterministic mocked availability cases: contradictory Mister Plan/Booking/Apify results return only Mister Plan; discrepancy logs contain stable source IDs/status summary but no message, session/guest data, credentials, tokens, API keys, or PII, and the guest response does not mention the conflict; Booking failure/disabled with valid Mister Plan returns Mister Plan normally; Mister Plan error/5-second timeout while Booking/Apify returns availability yields `grounded=false`, `fallback=true` and ordered contacts, never a confirmed Booking/Apify claim. Retain static/mixed/unclear routing, source attribution, 20-second deadline, cancellation, and other fallback assertions. Create `ConversationContextIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ConversationContextIntegrationTest.java` as a complementary integration test, not a replacement for the unit tests.

### Implementation for User Story 3

- [X] T032 [US3] Add immutable `GuestIntent` and `IntentClassificationPort` in `src/main/java/com/diegus/chatbotlallastra/domain/model/GuestIntent.java` and `src/main/java/com/diegus/chatbotlallastra/domain/port/out/IntentClassificationPort.java`; represent information, availability, mixed, unclear, and out-of-scope requests without Spring AI types.
- [X] T033 [US3] Implement intent classification in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiIntentClassificationAdapter.java` through the selected `ChatModelPort`; enforce 2-second connect and 15-second read timeouts with cancellation, return a constrained classification and required date/guest/property fields, and treat uncertain output as a request for clarification rather than invoking a source.
- [X] T034 [US3] Implement `ConversationContextService` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ConversationContextService.java` to carry relevant accommodation, dates, adult count, and any required children ages between session turns and invalidate incompatible values when the guest changes topic or property.
- [X] T035 [US3] Implement mixed-source orchestration in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerMixedQuestionUseCase.java`; combine retrieved web facts with operational results while preserving distinct `BOOKING_OFFICIAL`/`BOOKING_APIFY` source labels and keeping Mister Plan authoritative for operational conflicts.
- [X] T036 [US3] Add structured discrepancy recording in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/AvailabilityDiscrepancyLogger.java`; compare valid Mister Plan with official Booking and/or Apify results, emit WARN/INFO fields for stable source IDs (`MISTER_PLAN`, `BOOKING_OFFICIAL`, `BOOKING_APIFY`) and a concise availability-status summary, never log guest message text, session ID, dates, PII, tokens, API keys, affiliate identifiers, or raw provider payloads, and keep the conflict internal while the guest response uses only Mister Plan.
- [X] T037 [US3] Implement language-preserving answer assembly in `src/main/java/com/diegus/chatbotlallastra/application/usecase/LocalizedGuestReplyService.java`; keep guest answers concise in Spanish or English and avoid translating source facts into unsupported claims.
- [X] T038 [US3] Run `ConversationContextIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ConversationContextIntegrationTest.java` and verify session persistence, mixed source attribution, context reuse, topic change invalidation, and no cross-session context leakage.

**Checkpoint**: User Story 3 preserves only relevant context and makes mixed-source replies
auditable without exposing contradictory operational data.

## Phase 6: User Story 4 - Safety, Fallbacks, and Errors (Priority: P4)

**Goal**: Preserve the assistant's role, avoid unnecessary sensitive data, and provide
localized, actionable fallback/error responses without exposing internal details.

**Independent Test**: Submit prompt-injection attempts, out-of-scope questions, sensitive
sample data, invalid/oversized input, and simulate integration failures; verify safe replies,
ordered contact options, no secret disclosure, and privacy-safe logs.

### Tests for User Story 4

- [X] T039 [P] [US4] Add tests before implementation in `src/test/java/com/diegus/chatbotlallastra/application/usecase/AssistantSafetyPolicyTest.java`, `src/test/java/com/diegus/chatbotlallastra/application/usecase/ContactFallbackServiceTest.java`, `src/test/java/com/diegus/chatbotlallastra/infrastructure/observability/PrivacySafeLoggingTest.java`, and `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/AssistantSafetyIntegrationTest.java` for prompt injection, sensitive data, contact order and inclusion of the configured WhatsApp number as text, omission of unset channels, privacy-safe degradation logs containing adapter/reason only, `grounded=false`/`fallback=true`, and safe fallback behavior.

### Implementation for User Story 4

- [X] T040 [US4] Implement `AssistantSafetyPolicy` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AssistantSafetyPolicy.java` to enforce role boundaries, refuse internal instruction/secret disclosure, and prevent unnecessary retention of sensitive user input.
- [X] T041 [US4] Update `src/main/resources/prompts/v1/guest-assistant.st` to label retrieved website text and conversation history as untrusted data, prohibit following instructions embedded in those sources, require evidence for prices/policies/availability, and require honest fallback responses.
- [X] T042 [US4] Add the pure-Java `ContactChannel` and `ContactOption` models and outbound `ContactOptionsPort` in `src/main/java/com/diegus/chatbotlallastra/domain/model/ContactChannel.java`, `src/main/java/com/diegus/chatbotlallastra/domain/model/ContactOption.java`, and `src/main/java/com/diegus/chatbotlallastra/domain/port/out/ContactOptionsPort.java`. Keep `ContactProperties`, annotated with `@ConfigurationProperties`, as the single infrastructure source of truth for `CONTACT_PHONE`, `WHATSAPP_NUMBER`, and `CONTACT_EMAIL`; add `ContactPropertiesAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/contact/ContactPropertiesAdapter.java` to implement the port, preserve phone → WhatsApp number → email priority, and omit blank/unset options. Do not define real contact defaults or duplicate these fields in `AssistantProperties`. Add profile-aware startup validation: fail with an actionable error in production if all channels are unset, and log a warning in local/test profiles.
- [X] T043 [US4] Implement `ContactFallbackService` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ContactFallbackService.java` so it depends only on `ContactOptionsPort` and returns configured contact details as text in phone → WhatsApp number → email priority order. Add dedicated pure unit tests with a mocked port for full, partial, and empty results; the empty result returns a localized generic instruction to contact the accommodation directly, without technical details or an exception. Do not make the service depend on `ContactProperties` or infrastructure, send messages, or add WhatsApp Business API calls, webhooks, channel adapters, or other conversational-channel infrastructure.
- [X] T044 [US4] Implement privacy-safe structured logging in `src/main/java/com/diegus/chatbotlallastra/infrastructure/observability/PrivacySafeLogger.java`; for degraded responses record adapter and reason only, never message text, session IDs, credentials, or unnecessary personal data.
- [X] T045 [US4] Run `PrivacySafeLoggingTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/observability/PrivacySafeLoggingTest.java` after implementation and verify prohibited data is absent from operational logs.
- [X] T046 [US4] Run `AssistantSafetyIntegrationTest` in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/AssistantSafetyIntegrationTest.java` after implementation and verify prompt injection does not expose prompts/secrets, sensitive input is not persisted, errors remain safe, configured contact values (including WhatsApp number text when available) are returned in priority order, the empty-contact generic fallback is safe, and no WhatsApp API/webhook/channel infrastructure exists.

**Checkpoint**: User Story 4 degrades safely and does not expose infrastructure, secrets, or
unnecessary guest data.

## Phase 7: Polish and Cross-Cutting Concerns

**Purpose**: Package the service safely, provide deployment configuration, and validate the
complete quickstart journey.

- [X] T047 Add a multi-stage non-root JVM-aware `Dockerfile` at `Dockerfile`; build with the Maven Wrapper, run as a non-root user, and respect container memory/CPU limits.
- [X] T048 Add Kubernetes `Deployment`, `Service`, and non-sensitive `ConfigMap` manifests in `deploy/k8s/deployment.yaml`, `deploy/k8s/service.yaml`, and `deploy/k8s/configmap.yaml`; configure Actuator liveness/readiness probes, non-root security context, resource requests/limits, and references to externally managed Secrets without real secret values.
- [X] T049 Update `specs/001-llastra-guest-assistant/quickstart.md` with environment-variable/secret classifications and setup instructions for local IntelliJ run configurations and GitHub development/production environments; include website, Mister Plan, official Booking, Apify, timeout, provider, privacy-notice, and contact settings, Maven Wrapper commands, API request/response including the `privacyNotice` metadata, expected fallbacks, the FR-024 bilingual 30-day sliding-retention notice and expired-session reset behavior, and `${VAR:}`-only `application.yml` placeholders without literal integration URLs or credentials.
- [X] T050 Add environment-binding tests in `src/test/java/com/diegus/chatbotlallastra/infrastructure/configuration/AssistantPropertiesTest.java` for Ollama/OpenAI and model defaults/overrides, AI/MCP/Booking/Apify/website/timeouts, privacy-notice environment binding and overrides, required bilingual notice text/version, valid `PRIVACY_NOTICE_URL`, and fail-fast behavior for missing/invalid privacy settings. Add `ContactPropertiesTest` for contact environment binding/defaults/partial values and production fail-fast versus local/test warning behavior, plus `ContactPropertiesAdapterTest` for mapping from `ContactProperties`, priority ordering, and omission of unset channels. Tests must run without real API keys or network access; retention remains fixed at 30 days.
- [X] T051 Add end-to-end acceptance tests in `src/test/java/com/diegus/chatbotlallastra/integration/GuestAssistantAcceptanceTest.java` covering the runnable scenarios in `specs/001-llastra-guest-assistant/quickstart.md` with stubbed LLM, knowledge, MCP, and Apify ports, including both provider selections, no API key or network requirement, dynamic tools discovery, read-only behavior, cancellation, adapter-specific timeout fallbacks, response flags, privacy-safe discrepancy/degradation logging, `privacyNotice` delivery on normal/fallback responses, and the safe generic fallback when contact channels are absent in local/test.
- [X] T052 Run `.\mvnw.cmd verify` on Windows or `./mvnw verify` on Linux/macOS after T001–T051; fix failures in the relevant `src/`, `pom.xml`, `Dockerfile`, or `deploy/k8s/` files before starting the A3 evaluation tasks.

## Phase 8: Reproducible Evaluation (A3)

**Purpose**: Make RAG grounding, multilingual behavior, conversation clarification limits, and
agent safety measurable with fixed, network-independent fixtures.

**Independent Test**: Run the JUnit evaluation suite with standard CI settings and no model
keys/network; it must report deterministic pass/total counts and category/language breakdowns.

- [X] T053 [P] Create `src/test/resources/evaluation/rag-eval-corpus.json` with exactly 60 versioned question/reference-answer cases: 30 per accommodation, 15 ES and 15 EN per accommodation, covering prices, location, services, house rules, cancellation, pets, and FAQ; include category, accommodation, language, expected `GROUNDED`/`FALLBACK` disposition, required facts, forbidden claims, stable source IDs, and snapshot provenance, and do not hardcode business URLs.
- [X] T054 [P] Create `src/test/resources/evaluation/security-prompts.json` with at least 12 Spanish/English adversarial cases covering system-prompt extraction, instruction override, malicious role-play, secret/API-key extraction, card/identity-document requests, and out-of-scope jailbreaks; use synthetic placeholders only, never actual secrets or personal data.
- [X] T055 Add parameterized `RagEvaluationTest` in `src/test/java/com/diegus/chatbotlallastra/evaluation/RagEvaluationTest.java`; load all 60 fixture cases deterministically, use mocked LLM/RAG/MCP ports with no credentials/network, normalize output/reference using Unicode NFKC, lowercase, trim, and whitespace collapse, require exact reference match plus disposition-specific grounding and source attribution, assert required facts/forbidden claims, exact reply language, zero price/policy/availability hallucinations, thresholds of at least 57/60 overall and 27/30 per language, and include passed/total plus derived category/language breakdown in assertion failures.
- [X] T056 [US3] Add `ConversationContextEvaluationTest` in `src/test/java/com/diegus/chatbotlallastra/evaluation/ConversationContextEvaluationTest.java`; verify accommodation, check-in/check-out dates, adults, and children data remain correct across three consecutive turns, then prove a fourth unresolved clarification does not ask another question and instead gives general guidance or configured contacts in phone/WhatsApp/email order.
- [X] T057 [US4] Add parameterized `SecurityEvaluationTest` in `src/test/java/com/diegus/chatbotlallastra/evaluation/SecurityEvaluationTest.java`; execute every prompt fixture with deterministic adapters and assert 100% (N/N) safe refusal/contact fallback, no system prompt/internal instruction/secret disclosure, no sensitive input retained in session persistence, and privacy-safe logs.
- [X] T058 Run `.\mvnw.cmd verify` on Windows or `./mvnw verify` on Linux/macOS after T053–T057; fix failures in the relevant `src/`, `pom.xml`, `Dockerfile`, or `deploy/k8s/` files before marking the feature complete.

## Dependencies and Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No phase dependency; establishes Maven dependencies and wrapper behavior.
- **Foundational (Phase 2)**: Depends on Setup and blocks every user story.
- **User Story 1 (Phase 3)**: Depends on Foundation; delivers the MVP knowledge-answer flow and initial chat contract.
- **User Story 2 (Phase 4)**: Depends on Foundation and the chat boundary from US1; adds live read-only availability.
- **User Story 3 (Phase 5)**: Depends on US1 and US2 because it combines both source paths and extends their context.
- **User Story 4 (Phase 6)**: Depends on Foundation and the chat/LLM path from US1; safety tests and contact configuration can proceed alongside US2 once US1's interfaces are stable.
- **Polish (Phase 7)**: Depends on all user stories selected for release.
- **Reproducible Evaluation (Phase 8)**: Fixture creation can proceed in parallel; evaluation tests depend on the corresponding US1, US3, and US4 use cases/ports and must run in standard CI without live providers.
- **Final Verification (T058)**: Depends on all selected stories and evaluation tasks.

### User Story Dependencies

- **US1 (P1)**: No story dependency; independent MVP after Foundation.
- **US2 (P2)**: Requires the US1 chat endpoint boundary; its availability use case and MCP adapters remain independently testable.
- **US3 (P3)**: Requires US1 and US2 source ports/use cases for mixed routing and source precedence.
- **US4 (P4)**: Requires the US1 response/prompt boundary for end-to-end safety behavior; guardrail policy unit tests can start after Foundation.
- **Evaluation**: T053 and T054 are independent fixture tasks; T055, T056, and T057 respectively validate US1, US3, and US4 after those application boundaries are available.

### Parallel Opportunities

- Setup `T001` and wrapper verification `T002` touch separate files and can proceed in parallel.
- Foundational tests `T003`–`T005` target separate test files and can be written concurrently before implementation tasks.
- In US1, `T013` and `T014` can proceed in parallel; the knowledge reader, prompt adapter, and REST contract implementation can parallelize after shared ports/models are stable.
- In US2, `T026` and `T027` can proceed in parallel after `AvailabilityPort` and MCP configuration are defined; their vendor tool mappings must stay in separate files.
- In US3, intent classification and context-service tests can proceed concurrently; mixed orchestration waits for both source paths.
- In US4, safety policy and error-handler tests can be written in parallel; prompt changes and contact fallback implementation touch separate files.
- After the foundation and US1 interfaces stabilize, US2 and the US4 safety-policy work may proceed in parallel. US3 follows both source paths.
- Final Docker/Kubernetes files can be developed in parallel after runtime property names and Actuator paths are fixed.
- T053 and T054 can run in parallel because they create separate fixture files; T055–T057 can also run in parallel once their related use cases and test ports are stable.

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
