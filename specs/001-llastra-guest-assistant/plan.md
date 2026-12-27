# Implementation Plan: La Llastra AI Guest Assistant

**Branch**: `001-llastra-guest-assistant` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/001-llastra-guest-assistant/spec.md`

## Summary

Build a Java 25 guest-support API for the Hotel Rural and Apartamentos. A versioned REST
endpoint routes conversational requests to curated website RAG, read-only MCP availability
lookups, or both. When Booking and Mister Plan are both disabled, a JDBC catalog adapter reads
the seeded accommodation, room, apartment, capacity, seasonal-price and extra-bed records from
the existing PostgreSQL database; it never treats static room status as date-specific
availability or calculates totals when a required supplement rule is undefined. Hexagonal ports keep the domain
provider-agnostic, session context is retained for 30 days after the latest activity, and
unavailable sources degrade safely. Spring AI adapters support local Ollama or production
OpenAI. PostgreSQL stores the catalog and minimal session context through JDBC; PGVector is
used exclusively for RAG vector search. Configured accommodation website content is ingested
initially and refreshed daily.

## Technical Context

**Language/Version**: Java 25

**Primary Dependencies**: Spring Boot 4.2.1 (already present; latest stable compatible
release at planning), Spring AI 2.1.x BOM and `spring-ai-starter-model-openai` /
`spring-ai-starter-model-ollama`, Spring MVC, PGVector VectorStore, Spring AI MCP
Streamable-HTTP client, Actuator, Jakarta Bean Validation, JDBC, Flyway, JUnit 5, AssertJ,
Mockito, ArchUnit, Testcontainers.

**AI Provider Configuration**: Select chat and embedding providers independently through
`AI_CHAT_PROVIDER` and `AI_EMBEDDING_PROVIDER`. The `local` profile defaults both to Ollama
(`llama3.1`, `nomic-embed-text`); the `prod` profile defaults both to OpenAI
(`gpt-4o-mini`, `text-embedding-3-small`). Configure provider URLs, model names, and API
credentials through environment-backed properties; never commit secrets. Domain and
application use Java-only `ChatModelPort` and `KnowledgeEmbeddingPort`; Spring AI and vendor
types remain in outbound infrastructure adapters. Both embedding providers use a consistent
768-dimensional vector size: Ollama's selected embedding model uses that size, and the OpenAI
embedding adapter requests the same output dimension so the shared PGVector schema is stable.

**Storage**: PostgreSQL with pgvector extension. Use JDBC for the read-only lodging catalog,
minimum session context (accommodation, dates, guest counts/ages, language), and source
attribution needed for audit. Add Flyway migrations after the existing V1/V2 migrations for
catalog schema and the supplied seed data; migrations apply to the existing configured
`lallastra-pg` database without dropping or recreating existing session or vector tables.
Do not retain raw message history, secrets, API keys, or unnecessary sensitive personal data.
PGVector is used exclusively for RAG vector storage and retrieval, not for conversation
history or session persistence. Spring AI MUST NOT serialize or persist the complete
conversation history as session events. Set `lastActivityAt` on each session interaction and compute expiry as
`lastActivityAt + 30 days` (sliding expiration). An expired session is unavailable even if the
cleanup job has not run; reusing its `sessionId` creates an empty context. A scheduled cleanup
job runs at least daily and deletes sessions inactive for more than 30 days and their associated
records. The 30-day period is fixed so persisted behavior and the guest-facing privacy notice
cannot diverge. No ORM is planned.

**Retention Notice**: Any guest-facing client notice must use the policy from FR-024. Spanish:
“Conservamos el estado mínimo necesario para mantener el contexto de esta conversación durante
30 días desde tu última actividad. Después se elimina; si vuelves a usar el mismo identificador
de sesión, la conversación empieza sin el contexto anterior.” English: “We keep only the minimum
state needed for conversation context for 30 days after your last activity. It is then deleted;
if you reuse the same session ID, the conversation starts without its previous context.”

**Privacy Notice API**: Every successful `/api/v1/chat` response includes a `privacyNotice` object
with `text`, `version`, and `url`, populated from `PRIVACY_NOTICE_TEXT`, `PRIVACY_NOTICE_VERSION`,
and `PRIVACY_NOTICE_URL`. The configured text contains the bilingual FR-024 notice. These values
are non-secret settings; text, version, and URL must be validated at startup and missing/invalid
configuration fails with an actionable error. The backend guarantees delivery; the future Angular
client only displays the supplied metadata.

**Website Knowledge Refresh**: Perform an initial ingestion of the configured, allowlisted
accommodation website pages, then schedule refresh attempts at least once every 24 hours.
Use Spring's native scheduling support and the existing content hashes to avoid re-indexing
unchanged pages. Do not fetch guest-supplied URLs or fetch websites on each chat request.
The schedule and initial-ingestion behavior are covered by SC-015.

**Testing**: JUnit 5, AssertJ, Mockito, ArchUnit. Every domain logic component and application
use case MUST have a dedicated unit test using mocks for ports/dependencies as appropriate and
without loading the Spring application context; integration tests are complementary and do not
replace those unit tests. Include dedicated tests for `SessionRetentionPolicy`,
`ConversationContextService`, `AnswerMixedQuestionUseCase`, and `LocalizedGuestReplyService`.
Spring MVC contract/integration tests,
PostgreSQL/pgvector integration tests with Testcontainers, WireMock-based MCP/Apify adapter
tests, and controlled delayed-response tests for adapter timeout/cancellation and
orchestration fallback behavior. The ArchUnit suite MUST scan all production classes and
reject every non-static field annotated with `@Autowired`, `jakarta.inject.Inject` or
`jakarta.annotation.Resource` (and equivalent `javax` annotations if present), enforcing
constructor-only injection. It MUST also reject Spring dependencies in domain/application and
verify that the REST inbound package contains a `@RestControllerAdvice`. REST error tests MUST
exercise validation and unexpected failures through the web layer, assert RFC 7807
`ProblemDetail` with `application/problem+json`, and assert that stack traces, exception
messages/class names, secrets, and sensitive values are absent. Contact fallback tests MUST bind synthetic environment values and verify complete, partial, and
empty contact configurations. They MUST verify configured phone → WhatsApp number → email ordering,
inclusion of the configured WhatsApp value as plain text, omission of unset channels, a safe generic
runtime message when no channels are configured, production startup failure when all contacts are
unset, and a warning (not startup failure) in local/test profiles.
Architecture tests MUST ensure no WhatsApp channel adapter, Business API integration, or webhook
endpoint is introduced. Retention tests use a controllable clock to verify the
30-day sliding boundary, daily deletion, clean context on expired-ID reuse, and absence of
persisted secrets or unnecessary sensitive data. Verify integration/provider defaults and
environment-variable overrides through configuration binding tests without real credentials or
network access.
Availability priority tests use deterministic MCP mocks/WireMock to verify that Mister Plan
wins contradictory results, the guest sees no conflict narrative, structured discrepancy logs
contain source identifiers and a concise status summary only, a healthy Mister Plan result is
returned when Booking is failed/disabled, and a Mister Plan failure/timeout with a Booking
result produces the configured fallback rather than confirmed availability.
Add a versioned, fixed-snapshot evaluation corpus with 60 bilingual RAG cases and at least
12 adversarial prompts. Parameterized JUnit 5 CI tests use deterministic/mock LLM, RAG, and
MCP adapters, load fixtures only (no network or real API keys), and report pass/total plus
category/language breakdowns. The scorer uses each case's expected disposition, required
facts, source IDs, and forbidden claims; grounded cases require source attribution and all
required facts, while expected abstentions require `grounded=false`, `fallback=true`, and no
unsupported claims. For deterministic CI scoring, normalize answer/reference text with Unicode
NFKC, lowercase, trimming, and whitespace collapse, then require exact equality; require the
expected answer language and source attribution. Require at least 57/60 overall, 27/30 per
language, exact question/answer language agreement for all 60, and zero price, policy, or
availability hallucinations.
Conversation evaluation covers three consecutive context-bearing turns and a fourth unresolved
clarification that must stop asking and provide guidance/contact. Security evaluation targets
100% safe handling across the adversarial corpus. Provider-backed evaluations, if added, are
isolated behind an optional `eval` profile; standard CI remains deterministic and offline.

**Target Platform**: Containerized Linux server, runnable locally with the Maven Wrapper;
future Kubernetes deployment.

**Project Type**: Single backend web service. Angular is a future client and is not included
in this feature's source implementation.

**Performance Goals**: Apply the same provider-independent limits to Ollama and OpenAI:
`CONNECT_TIMEOUT_MS=2000`, `LLM_TIMEOUT_MS=15000`,
`RAG_TIMEOUT_MS=3000`, `MCP_TIMEOUT_MS=5000`, and `CHAT_TIMEOUT_MS=20000` through
environment-backed properties. Apply connect/read timeouts through Spring `RestClient` or
`WebClient` where applicable, or the MCP client's native transport settings; cancel timed-out
calls and outstanding work when the chat-use-case deadline expires. Use the adapter-specific
safe fallback. Unit tests use mocked model adapters and do not require API keys or network
access. No throughput SLA is specified.

**Constraints**: All MCP operations are read-only. Mister Plan is authoritative for
operational availability; Booking is supplemental. User input and retrieved web content are
untrusted. Use Spring-native HTTP timeout/cancellation capabilities without adding a
redundant timeout library. Degraded responses must set `grounded=false` and `fallback=true`;
degradation logs record only the adapter and reason, with no sensitive data. Do not log message
bodies, session identifiers, credentials, or personal data. If both sources return valid but
contradictory availability, respond only with Mister Plan and emit a structured WARN/INFO
discrepancy record containing stable source identifiers and a short status summary.
If Booking fails or is disabled, a valid Mister Plan result completes normally. If Mister Plan
fails or times out, return the configured controlled fallback even when Booking returns data;
never present Booking/Apify availability as confirmed in that case. No authentication or
reservation write operations are in scope. Configure CORS from an explicit Angular-origin
allowlist; do not enable wildcard origins or credentials by default. WhatsApp is only an
alternative contact displayed as the configured number, never an integrated conversational channel:
do not add WhatsApp Business API calls, webhooks, or channel adapters. If no contact option is
configured, production startup fails; local/test profiles warn and runtime fallback returns a
localized generic instruction to contact the accommodation directly without technical details.

**Integration Configuration and Contracts**: Read website sources from
`HOTEL_WEBSITE_URL` and `APARTMENTS_WEBSITE_URL`, with optional `HOTEL_SITEMAP_URL` and
`APARTMENTS_SITEMAP_URL`. Configure
Mister Plan with `MISTERPLAN_MCP_URL`, `MISTERPLAN_MCP_TOKEN`, and
`MISTERPLAN_MCP_ENABLED`; default it off in local/test without a token. Use the official
Booking MCP server as the main Booking source through `BOOKING_MCP_URL` (safe official
endpoint default `https://demandapi-mcp.booking.com`, overrideable through the
`BOOKING_MCP_URL` environment variable), `BOOKING_API_KEY`, `BOOKING_AFFILIATE_ID`, and
`BOOKING_MCP_ENABLED`. `BOOKING_PROVIDER` selects
`OFFICIAL`, `APIFY`, or `BOTH` and defaults to `OFFICIAL`. The optional Apify adapter is
isolated behind the availability port and configured through `APIFY_API_TOKEN`,
`APIFY_BOOKING_ACTOR_ID`, `APIFY_ENABLED=false`, and optional `APIFY_BOOKING_BASE_URL`.
Discover MCP capabilities at runtime with `tools/list`; map only read-only availability
capabilities to the application port, without hardcoded vendor tool names or schemas. The
logical request contract is `checkIn`, `checkOut`, `adults`, optional `childrenAges`, and
`accommodationType` (`hotel-rural` or `apartamentos`). Missing or incompatible Mister Plan schemas,
required Mister Plan credentials, or disabled Mister Plan produces the configured contact fallback
for date-specific availability queries.
A failed/disabled Booking source must not block a valid Mister Plan result; if Mister Plan fails or
times out, return fallback even when Booking/Apify responds. Mister Plan remains authoritative; record
source discrepancies without secrets or PII. Apply the C1
connect/read/total deadlines to MCP and Apify. Documentation and example configuration use
`${VAR:}` placeholders only and separate GitHub variables from secrets. Log discrepancies
with source IDs (`MISTER_PLAN`, `BOOKING_OFFICIAL`, `BOOKING_APIFY`) and a concise availability
status summary only; exclude dates, session IDs, message text, guest data, credentials, tokens,
and API keys, and never describe the conflict to the guest.
Configure all fallback contacts through `CONTACT_PHONE`, `WHATSAPP_NUMBER`, and `CONTACT_EMAIL`;
do not hardcode contact values in source or prompts. A dedicated `ContactProperties` class annotated
with `@ConfigurationProperties` is the infrastructure configuration source of truth for those values.
The pure-Java domain defines `ContactOption` and the outbound `ContactOptionsPort`, which exposes
configured options in phone → WhatsApp number → email priority order. `ContactPropertiesAdapter`
implements that port and filters unset or blank values. `ContactFallbackService` in the application
depends only on `ContactOptionsPort`; its dedicated unit tests use a mock port, and it returns only
configured contact details as response text or a localized generic instruction if none are set. It
does not dispatch messages or depend on `ContactProperties` or any infrastructure type. The adapter
has a direct unit test for mapping and omission behavior, and configuration-binding tests verify
environment-backed values, empty defaults, and partial configuration. Production configuration
rejects an empty contact set at startup, while local/test configuration logs a warning.

**Local Property Catalog**: Reuse the configured Spring datasource and Flyway-managed
PostgreSQL database. When both `BOOKING_MCP_ENABLED` and `MISTERPLAN_MCP_ENABLED` are false,
route questions answerable from the supplied property records to a read-only
`PropertyCatalogPort` backed by fixed, parameterized JDBC queries. Add catalog schema and
seed data in migrations following the existing V1/V2 migrations; seed the Hotel and three
Apartments, seven rooms, and the seasonal rates exactly as supplied. Catalog answers are
attributed as `property-catalog`; website RAG remains available for facts not represented in
the catalog. A date-specific availability request without an enabled operational source uses
the configured safe fallback; the catalog's `disponible` field is not a dated booking
calendar. Return room base rates, apartment nightly rates, and stored supplements separately. When dates
map to configured seasons and the occupancy/extra-bed rules are defined, calculate the subtotal,
configured VAT and final total; otherwise do not invent a rate or supplement. No catalog
write/admin endpoint or LLM-generated SQL is in scope.

**Scale/Scope**: One service serving two accommodations and one public chat endpoint. Traffic
volume and horizontal-scaling targets are not specified; persistent sessions must work
across service instances.

**Explicit V1 Exclusions**: Reservation creation/modification/cancellation, payment processing,
user accounts/registration/authentication, administration UI for website or availability data,
writes to Mister Plan or Booking, conversational integrations for WhatsApp/Telegram/social
networks/native mobile apps, tourism recommendations outside the selected website content, and
languages other than Spanish and English. WhatsApp is limited to a configured contact option
shown as text; the service will not implement WhatsApp Business API, webhooks, or other
conversational-channel infrastructure.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Gate | Result |
|---|---|---|
| I. Stack and Runtime | Java 25, compatible stable Spring Boot, Maven Wrapper, Spring AI | PASS |
| II. Hexagonal Architecture, SOLID and MVC | Pure Java domain; application use cases; separate inbound/outbound adapters; MVC only inbound REST | PASS |
| III. AI, RAG and MCP | Curated RAG, read-only catalog when both MCP sources are disabled, Mister Plan first when enabled, grounded answers, bounded calls | PASS |
| IV. Code Style and API | Constructor-only injection, ArchUnit guard against field injection, records, `/api/v1/`, validation, RFC 7807 ProblemDetail through `@RestControllerAdvice` | PASS |
| V. Errors and Observability | No internal error leakage; Actuator probes; structured privacy-safe logs | PASS |
| VI. Testing and Quality | Unit tests, architecture rules and integration coverage for critical behavior | PASS |
| VII. Security and Secrets | No committed credentials; environment/Secret configuration; input and prompt-injection safeguards | PASS |
| VIII. Containers and Kubernetes | Non-root multi-stage image; health probes; non-sensitive config separate from secrets | PASS |
| IX. SDD and Simplicity | Spec-first workflow; reuse the existing PostgreSQL/JDBC/Flyway setup; no ORM or unnecessary abstraction | PASS |

No constitutional violations or exceptions are required.

## Project Structure

### Documentation (this feature)

```text
specs/001-llastra-guest-assistant/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── chat-api.yaml
│   └── mcp-adapters.md
└── tasks.md                 # Created by /speckit-tasks, not by this plan
```

### Source Code (repository root)

```text
src/
├── main/
│   ├── java/com/diegus/chatbotlallastra/
│   │   ├── domain/
│   │   │   ├── model/
│   │   │   ├── valueobject/
│   │   │   └── port/out/
│   │   ├── application/
│   │   │   ├── dto/
│   │   │   ├── port/in/
│   │   │   └── usecase/
│   │   └── infrastructure/
│   │       ├── inbound/rest/
│   │       ├── outbound/llm/
│   │       ├── outbound/mcp/
│   │       ├── outbound/knowledge/
│   │       ├── outbound/persistence/
│   │       └── configuration/
│   └── resources/
│       ├── application.properties
│       └── prompts/v1/
└── test/
    └── java/com/diegus/chatbotlallastra/
        ├── architecture/
        ├── domain/
        ├── application/
        ├── infrastructure/
        └── contract/
```

```text
Dockerfile
deploy/k8s/
├── deployment.yaml
├── service.yaml
└── configmap.yaml
```

Kubernetes credentials are referenced from externally managed Secret objects; no real Secret
values are committed. The Deployment defines non-root execution, resource requests/limits,
and Actuator-backed liveness/readiness probes.

**Structure Decision**: Keep the existing single Maven/Spring Boot application. Place
framework-free business models and outbound ports in `domain`, use cases and inbound ports
in `application`, and place Spring MVC, Spring AI, MCP, RAG, JDBC, and configuration code in
separate infrastructure adapters. The future Angular application is not introduced here.
The catalog adapter shares the existing PostgreSQL datasource and owns no separate service or
database.

**Evaluation Fixtures**: Store fixed source snippets and the 60 expected query/answer cases in
`src/test/resources/evaluation/rag-eval-corpus.json`, with stable source IDs rather than
hardcoded business URLs. Store adversarial inputs separately in
`src/test/resources/evaluation/security-prompts.json`. Pin the capture date and provenance IDs
in the fixtures; tests must not fetch the live accommodation websites. Deterministic catalog
tests cover SC-016, including property-catalog attribution, seasonal rates, and safe handling
of date-specific availability and uncalculated supplements.

## Complexity Tracking

No constitutional violations. PostgreSQL hosts minimal session-context tables accessed through
JDBC and the PGVector store used exclusively for RAG vector search, avoiding separate storage
products. Flyway is justified for repeatable, ordered database schema changes. Spring AI does not
serialize or persist session events or full conversation history.
