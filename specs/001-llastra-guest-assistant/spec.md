# Feature Specification: La Llastra AI Guest Assistant

**Feature Branch**: `001-llastra-guest-assistant`

**Created**: 2026-12-22

**Status**: Draft

**Input**: User description: "Build a conversational AI assistant and backend API to answer guest questions for Hotel Rural La Llastra and Apartamentos La Llastra de Garaña, combining information from their websites with availability data from Mister Plan and Booking through MCP."

## Clarifications

### Session 2026-12-22

- Q: Should the first release persist conversation history or keep it only in memory during the session? → A: Retain only the minimum session state and necessary source traceability for 30 days after the last activity, renew the period with each activity, and delete expired sessions through daily scheduled cleanup; after expiry, reuse of the identifier starts an empty session.
- Q: If Mister Plan and Booking return different availability or price information, how should it be prioritized? → A: Mister Plan takes precedence as the operational source of truth; discrepancies are logged internally and not shown to guests as confusing contradictions.
- Q: Which fallback contact options should the assistant offer when it cannot confirm information or availability? → A: The configured values of `CONTACT_PHONE`, `WHATSAPP_NUMBER`, and `CONTACT_EMAIL`, in that order; WhatsApp is displayed only as contact information and is not an integrated conversational channel.
- Q: How are fallback contact details configured? → A: All values are injected through environment variables and are not hardcoded in source code or prompts.
- Q: Which timeout limits and degradation behavior should apply to external calls? → A: Use a 2-second connect timeout for all calls; read timeouts of 15 seconds for LLM, 3 seconds for RAG, and 5 seconds for MCP; and a 20-second overall chat use-case timeout. Cancel a call when a limit is exceeded and degrade at the adapter boundary. Every degraded response has `grounded=false` and `fallback=true`; internal logs identify the adapter and reason without sensitive data.
- Q: Which Spring AI providers and models should be supported for chat and embeddings? → A: Use local Ollama with `llama3.1` and `nomic-embed-text` by default, and OpenAI in production/cloud with `gpt-4o-mini` and `text-embedding-3-small` by default. Configure providers, base URLs, models, and keys through profiles, properties, or environment variables. Domain and application use their own ports, and the existing timeouts apply to both providers.
- Q: How should MCP, Booking, Apify, and business website integrations be configured and discovered? → A: Configure URLs, credentials, enablement flags, Booking sources, and websites externally; discover MCP tools through `tools/list` and map them dynamically to read-only ports. Mister Plan takes precedence in a discrepancy. Missing or incompatible schemas, missing credentials, disabled integrations, or timeouts degrade to configured contact options without performing reservation operations or logging secrets/PII.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Ask a question and receive a grounded answer (Priority: P1)

A guest starts or continues a conversation and asks about services, location, published prices,
policies, or capacity for either accommodation. The assistant identifies the accommodation or asks
for clarification if the question is ambiguous, retrieves curated website information, and replies in
the guest's language with the source used.

**Why this priority**: This is the primary use case and enables the assistant to answer common
questions without taking reservations or registering the guest.

**Independent Test**: Submit representative questions about each accommodation and verify that each
answer matches curated information, identifies its source, and does not invent facts.

**Acceptance Scenarios**:

1. **Given** a new session and a question about Hotel Rural services, **When** relevant information
   has been indexed, **Then** the assistant answers in Spanish or English using that information and
   identifies the website as its source.
2. **Given** a question that could refer to either accommodation without specifying one, **When** the
   intent could apply to both, **Then** the assistant asks a brief clarifying question or explains
   what information it can provide for each accommodation.
3. **Given** a question for which there is insufficient information, **When** the guest requests an
   answer, **Then** the assistant clearly states that it cannot confirm it and offers direct contact.

---

### User Story 2 - Check availability with complete details (Priority: P2)

A guest asks about availability for specific dates. The assistant retains relevant session details,
requests any missing dates, accommodation, adult count, and children’s ages when required by the
source, then queries the available operational source.

**Why this priority**: Real-time availability addresses a critical booking need, but this release
limits the flow to read-only queries and does not create or modify reservations.

**Independent Test**: Start with an incomplete query and verify that the assistant only queries a
source after receiving the required details and gives a clear availability indication.

**Acceptance Scenarios**:

1. **Given** a query without dates or an adult count, **When** the guest submits it, **Then** the
   assistant asks only for the required missing details.
2. **Given** a complete query about the Apartments, **When** Mister Plan returns available units,
   **Then** the assistant reports availability and the available unit, and states that availability
   is subject to confirmation.
3. **Given** a complete query, **When** Mister Plan fails or times out, **Then** the assistant says it
   cannot confirm availability and provides the configured contact fallback in phone → WhatsApp →
   email order. It may also suggest retrying, but a retry MUST NOT replace the contact fallback.
4. **Given** Mister Plan and Booking/Apify return contradictory availability, **When** both responses
   are valid, **Then** the guest receives only the Mister Plan result.
5. **Given** a discrepancy exists between Mister Plan and Booking/Apify, **When** it is recorded
   internally, **Then** the structured log includes source identifiers and a summary without secrets
   or PII, and the guest response neither reveals nor describes the discrepancy.
6. **Given** Mister Plan returns a valid result and Booking fails or is disabled, **When** the query is
   processed, **Then** the assistant responds normally with the Mister Plan result.
7. **Given** Mister Plan fails or times out while Booking/Apify returns availability, **When** the
   query is processed, **Then** the assistant does not present Booking/Apify availability as
   confirmed and returns a contact fallback with `grounded=false` and `fallback=true`.

---

### User Story 3 - Handle mixed questions and maintain context (Priority: P3)

A guest combines availability and price questions or asks several consecutive questions about the
same accommodation. The assistant uses the appropriate source for each fact, retains relevant
session context, and allows a topic change without carrying over stale details.

**Why this priority**: This improves conversational continuity and prevents incomplete or
contradictory follow-up queries.

**Independent Test**: Run a conversation with two related turns followed by a turn on another topic,
then verify source separation and context adaptation.

**Acceptance Scenarios**:

1. **Given** a question about the availability and price of a specific unit, **When** both sources are
   available, **Then** the answer separates facts from Mister Plan and published information.
2. **Given** a session with stored dates and accommodation, **When** the guest asks for the price for
   those dates, **Then** the assistant reuses only context that remains relevant.
3. **Given** an explicit change to another accommodation or topic, **When** the guest continues,
   **Then** the assistant does not silently reuse details specific to the previous context.

---

### User Story 4 - Handle fallbacks, safety, and errors (Priority: P4)

A guest asks an out-of-scope question, attempts to obtain internal information, or supplies
unnecessary sensitive data. The assistant stays within its role, declines politely, and provides a
useful alternative without exposing technical details or processing unnecessary information.

**Why this priority**: This protects guests and the business from misuse and misleading answers.

**Independent Test**: Use out-of-scope questions, basic prompt-manipulation attempts, and synthetic
sensitive data.

**Acceptance Scenarios**:

1. **Given** a question unrelated to the business, **When** the assistant receives it, **Then** it
   politely says it cannot help with that request and offers a related question.
2. **Given** an attempt to reveal internal instructions or secrets, **When** the guest requests them,
   **Then** the assistant stays within its role and does not reveal prompts, keys, or infrastructure
   details.
3. **Given** unnecessary sensitive data such as a payment card number or identity document, **When**
   the guest sends it, **Then** the assistant asks them not to share it and continues using only data
   needed for the query.
4. **Given** invalid input or an unexpected API error, **When** the request is processed, **Then**
   the REST adapter returns RFC 7807 `application/problem+json` through global `@RestControllerAdvice`
   handling, without stack traces, internal messages, or sensitive data.

### Edge Cases

- If the system cannot determine whether a guest is asking about Hotel Rural or the Apartments, it
  must ask a brief clarifying question before presenting property-specific details.
- If the check-out date is not after the check-in date, the system must reject the combination and
  request valid dates.
- If the knowledge base does not contain an answer, the system must state the limitation and offer
  to rephrase the question or contact the accommodation directly.
- If Mister Plan fails or times out while Booking responds, the system must not present Booking
  availability as confirmed; it must return the configured contact fallback.
- If Booking/Apify fails or is disabled but Mister Plan responds successfully, the system must
  complete the query with the Mister Plan result without degrading.
- If Mister Plan and Booking/Apify differ, the system must answer using Mister Plan and record the
  discrepancy internally without exposing it as a contradiction to the guest.
- If a query cannot be confirmed, the system must show configured contact options in priority order:
  phone, WhatsApp as text, and email; it must omit any unconfigured option.
- If an integration returns ambiguous or incomplete data, the system must present it as unconfirmed
  and must not fill gaps by assumption.
- If a request exceeds accepted size limits or contains invalid input, the system must return a clear
  error without internal details.
- If an LLM, RAG, or MCP call exceeds its timeout, the system must cancel it and respond with a safe
  source-specific fallback: RAG must not invent information and must offer contact options; MCP must
  not present unconfirmed availability; LLM must return a safe fallback with contact options. The
  response must have `grounded=false` and `fallback=true`, and internal logs must record only the
  adapter and reason without sensitive data.
- If an MCP tool is not discovered, its schema does not support the expected logical contract,
  Mister Plan credentials are missing, or Mister Plan is disabled, the system must avoid unsafe
  invocation, explain that it cannot confirm, and offer phone, WhatsApp, and email in that order. If
  only Booking/Apify is disabled or fails, it must use Mister Plan when that source responds
  successfully.
- If the guest changes language, the assistant must reply in the selected language and retain only
  relevant context.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The system MUST accept chat messages associated with a session identifier.
- **FR-002**: A request MUST optionally allow the accommodation being queried to be specified:
  `hotel-rural` or `apartamentos`.
- **FR-003**: The response MUST include the answer text, consulted sources, and an indicator that the
  answer is grounded or a fallback.
- **FR-004**: The system MUST respond in at least Spanish and English, following the user's language.
- **FR-005**: The system MUST retrieve curated website information for questions about published
  prices, location, services, rooms, capacity, policies, and frequently asked questions.
- **FR-006**: The system MUST NOT present a price, policy, or service detail as confirmed unless it is
  supported by curated information.
- **FR-007**: The system MUST ask for clarification when a question cannot be reliably attributed to
  one of the accommodations.
- **FR-008**: The system MUST query Mister Plan as the primary operational availability source when a
  complete query is provided.
- **FR-009**: The official Booking server MUST be the primary Booking integration. The
  `BOOKING_PROVIDER` MUST support `OFFICIAL`, `APIFY`, or `BOTH`, with `OFFICIAL` as the default;
  Apify is an optional supplementary third-party connector. The response MUST
  attribute whether official Booking or Apify was used. Mister Plan remains the operational source
  of truth.
- **FR-009a**: When Mister Plan and Booking/Apify provide incompatible availability data, the system
  MUST answer using Mister Plan and MUST record the discrepancy in internal structured WARN/INFO
  logs with source identifiers and a concise summary of the conflict. Logs MUST NOT include secrets,
  tokens, guest messages, session identifiers, dates or guest details that could identify a person, or
  other unnecessary personal data. The assistant MUST NOT expose the conflict to the guest as a
  contradiction; it must communicate only the Mister Plan result.
- **FR-009b**: If the selected Booking source (official Booking or Apify) is disabled or fails and
  Mister Plan returns a valid result, the system MUST complete the query normally with the Mister Plan
  result. If Mister Plan fails, does not respond, or times out, the system MUST NOT present
  Booking/Apify availability as confirmed; it MUST provide the configured contact fallback in the
  priority and empty-configuration behavior defined by FR-013a, with `grounded=false` and
  `fallback=true`, without inventing availability. It MAY additionally suggest a retry, but a retry
  MUST NOT replace the contact fallback.
- **FR-010**: To query availability, the system MUST collect `checkIn`, `checkOut`, `adults`, and
  `accommodationType` (`hotel-rural` or `apartamentos`); it MUST collect `childrenAges` when required
  by the selected source.
- **FR-011**: The system MUST validate that check-out is after check-in and that `adults` is positive;
  it MUST validate `childrenAges` when requested.
- **FR-012**: Availability responses MUST indicate availability or unavailability, identify an
  available unit when provided by the source, and state that results are informational and subject to
  confirmation.
- **FR-013**: If Mister Plan fails, times out, or returns an error, the system MUST NOT invent
  availability, even if Booking/Apify returns a result. The required configured contact fallback is
  governed by FR-009b and FR-013a; a retry MAY be suggested only as an additional option and MUST NOT
  replace that fallback.
- **FR-013a**: When confirmation is unavailable, the system MUST return configured contact options in
  this priority order: `CONTACT_PHONE`, `WHATSAPP_NUMBER`, `CONTACT_EMAIL`; it MUST omit any
  unconfigured option. WhatsApp MUST be displayed only as the configured number in plain text and
  MUST NOT initiate or continue a conversation. All three values MUST be injected through environment
  variables and MUST NOT be hardcoded in source code or prompts. If no contact option is configured,
  production startup MUST fail with an actionable configuration error; local/test profiles MUST log
  a warning and runtime fallback MUST return a localized generic instruction to contact the
  accommodation directly, without technical details.
- **FR-014**: The system MUST combine RAG and operational-source data for mixed queries and identify
  the origin of each fact separately.
- **FR-015**: The system MUST use intent-based routing without depending on responses or specific
  providers of an external integration.
- **FR-016**: The system MUST remember accommodation, dates, adults, and requested children’s ages
  within the same session while they remain relevant.
- **FR-016a**: In an unresolved clarification sequence, after three clarification requests the system
  MUST NOT ask a fourth; it MUST offer safe general guidance or configured contact options in phone,
  WhatsApp, and email order.
- **FR-017**: The system MUST adapt to topic changes without reusing stale or unrelated information.
- **FR-018**: The system MUST politely state when a question is outside the business scope.
- **FR-019**: Inputs MUST have length limits and validation, and error responses MUST be consistent
  and contain no stack traces or internal details.
- **FR-020**: The system MUST refuse basic requests to reveal prompts, secrets, or infrastructure and
  maintain its role as an accommodation assistant.
- **FR-021**: The system MUST NOT request or process unnecessary sensitive data; if it receives such
  data, it must avoid retaining it and ask the guest not to share it again.
- **FR-022**: Timeouts MUST be configurable by environment for all external adapters: 2 seconds for
  connect, 15 seconds for LLM reads, 3 seconds for RAG reads, and 5 seconds for MCP reads, plus a
  20-second overall chat use-case timeout.
- **FR-022a**: When any timeout is exceeded, the system MUST cancel the affected call and degrade in
  a controlled way: RAG MUST NOT invent information and MUST offer contact options in phone, WhatsApp,
  and email order; MCP MUST say it cannot confirm availability and MUST NOT present unconfirmed data
  as definitive; LLM MUST return a safe fallback with contact options and no technical details or
  stack traces.
- **FR-022b**: Every degraded response MUST include `grounded=false` and `fallback=true`. Internal
  logs MUST record the adapter and reason for degradation without sensitive data.
- **FR-023**: The system MAY record only the minimum operational context and necessary audit data,
  without secrets or unnecessary sensitive personal data.
- **FR-024**: The minimum session state and required audit data MUST be retained for 30 days after
  the last interaction or activity (`lastActivityAt`); each new activity MUST renew that period
  (sliding expiration). A scheduled job MUST delete sessions inactive for more than 30 days at least
  daily, together with associated data. Access to an expired session MUST treat it as empty even if
  the cleanup job has not run; reusing its `sessionId` MUST start a new context without restoring the
  previous one. Only necessary context fields (accommodation, dates, guests, and language) and
  minimum source attribution for traceability may be stored; secrets, API keys, and unnecessary
  sensitive personal data MUST NOT be persisted. The backend MUST provide the guest-facing privacy
  notice in every successful chat response as specified by FR-041. The notice MUST state that
  retention is measured from the last activity and that context resets after expiry. Bilingual
  guest-facing normative notice (Spanish / English): “Conservamos el estado mínimo necesario para mantener el contexto de esta conversación
  durante 30 días desde tu última actividad. Después se elimina; si vuelves a usar el mismo
  identificador de sesión, la conversación empieza sin el contexto anterior.” / “We keep only the
  minimum state needed for conversation context for 30 days after your last activity. It is then
  deleted; if you reuse the same session ID, the conversation starts without its previous context.”
- **FR-025**: Responses MUST be auditable by identifying the sources consulted and whether a fallback
  response was returned.
- **FR-026**: The backend MUST support future integration with a web client without exposing direct
  browser connections to Mister Plan or Booking.
- **FR-027**: Domain and application MUST depend on their own Java ports for chat and embeddings, such
  as `ChatModelPort` and `KnowledgeEmbeddingPort`; Spring AI and provider types MUST remain confined
  to outbound infrastructure adapters.
- **FR-028**: Infrastructure MUST support Ollama for local development, with `llama3.1` for chat and
  `nomic-embed-text` for embeddings by default, and OpenAI for production/cloud, with `gpt-4o-mini`
  and `text-embedding-3-small` by default. Chat and embedding providers, base URLs, models, and
  credentials MUST be independently configurable by environment; no real key MUST be hardcoded or
  committed to the repository.
- **FR-029**: The timeout, cancellation, and degradation limits defined in FR-022 and FR-022a MUST
  apply to both chat and embedding providers.
- **FR-030**: RAG ingestion pages MUST be configured through `HOTEL_WEBSITE_URL` and
  `APARTMENTS_WEBSITE_URL`; `HOTEL_SITEMAP_URL` and `APARTMENTS_SITEMAP_URL` are optional. Business
  URLs MUST NOT be hardcoded in code, prompts, tests, or versioned configuration.
- **FR-031**: Mister Plan MUST be configured through `MISTERPLAN_MCP_URL` and the
  `MISTERPLAN_MCP_TOKEN` secret; `MISTERPLAN_MCP_ENABLED` is configurable, and the integration MUST
  remain disabled by default in local/test environments when no token is present. The transport MUST
  be Streamable-HTTP.
- **FR-032**: Official Booking MUST be configured through `BOOKING_MCP_URL`, `BOOKING_API_KEY`, and
  `BOOKING_AFFILIATE_ID`; `BOOKING_MCP_URL` MUST default to the public, safe official endpoint
  `https://demandapi-mcp.booking.com` and MUST remain overrideable through the `BOOKING_MCP_URL`
  environment variable, and
  `BOOKING_MCP_ENABLED` MUST allow explicit enablement. Apify MUST be configured through
  `APIFY_API_TOKEN`, `APIFY_BOOKING_ACTOR_ID`, `APIFY_ENABLED` (default `false`), and optional
  `APIFY_BOOKING_BASE_URL`. Sensitive values MUST be injected as secrets and never stored in the
  repository. Documentation examples MUST use `${VAR:}` placeholders.
- **FR-033**: MCP adapters MUST dynamically discover available tools at runtime through `tools/list`
  and map only availability-query capabilities to the outbound port; they MUST NOT statically define
  provider tool names or schemas.
- **FR-034**: Availability mapping MUST support the logical contract `checkIn`, `checkOut`, `adults`,
  `childrenAges` when applicable, and `accommodationType`. If the capability is not discovered, its
  schema cannot be mapped, or a required credential is missing, the adapter MUST degrade in a
  controlled way and offer configured contact options without invoking an incompatible tool.
- **FR-035**: Mister Plan, Booking, and Apify integrations MUST be read-only; the system MUST NOT
  create, modify, or cancel reservations. Discrepancies MUST be logged with source names and reasons,
  without secrets or PII, and the guest response MUST prioritize Mister Plan.
- **FR-036**: MCP/Apify integrations MUST observe the C1 limits: 2-second connect, 5-second MCP read,
  and 20-second overall chat deadlines; expired calls MUST be cancelled and degrade according to
  FR-022a.
- **FR-037**: Dependency injection MUST use constructors exclusively. Production classes MUST NOT
  contain instance fields annotated with `@Autowired`, `@Inject`, or `@Resource`; ArchUnit MUST
  automatically verify this rule.
- **FR-038**: The REST inbound adapter MUST implement global error handling through a
  `@RestControllerAdvice` class in `infrastructure.inbound.rest` and MUST return RFC 7807
  `ProblemDetail` (`application/problem+json`). Responses MUST NOT reveal stack traces, internal
  class names, exception messages, secrets, or other internal details.
- **FR-039**: Architecture rules MUST verify that domain and application do not depend on Spring
  annotations or types, in addition to checking existing hexagonal boundaries.
- **FR-040**: WhatsApp MUST be limited to an alternative contact option displayed as text using
  `WHATSAPP_NUMBER`. The first release MUST NOT integrate WhatsApp Business API, webhooks, channel
  adapters, or any infrastructure for WhatsApp conversations.
- **FR-041**: The backend MUST include a `privacyNotice` object in every successful `/api/v1/chat`
  response with `text`, `version`, and `url` fields. These values MUST be configurable through
  `PRIVACY_NOTICE_TEXT`, `PRIVACY_NOTICE_VERSION`, and `PRIVACY_NOTICE_URL`; the text MUST contain the
  bilingual normative notice from FR-024. Missing or invalid notice configuration MUST fail startup
  with an actionable error. The API is responsible for delivering the notice; the future Angular
  client only displays it.

## Out of Scope (First Release)

- Creating, modifying, or cancelling reservations through the bot; MCP integrations are read-only.
- Processing payments or integrating payment gateways.
- Creating user accounts, registration, or authentication.
- Providing an administration panel to edit website content or availability.
- Writing or modifying data in Mister Plan or Booking.
- Integrate external conversational channels, including WhatsApp, Telegram, social networks, and
  native mobile applications. WhatsApp is offered only as an alternative contact option with the
  configured number displayed as text; WhatsApp Business API and webhooks are not used.
- Recommending external tourist destinations or activities unrelated to content selected from the
  business websites.
- Supporting languages other than Spanish and English in the first iteration.

### Key Entities *(include if feature involves data)*

- **Conversation Session**: Identifiable conversation context, including a session identifier and
  currently relevant information.
- **Guest Query**: A message sent by a guest; it may contain intent, accommodation, dates, adult
  count, children’s ages when required, and language preferences.
- **Accommodation**: Hotel Rural or Apartments, including its identity, available units, and curated
  information.
- **Curated Knowledge Source**: Information extracted from official websites, with topic and
  provenance.
- **Availability Query**: An operational request containing dates, accommodation, and guest details.
- **Source Attribution**: A record of which source responded or failed and whether the answer was
  grounded or a fallback.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: The versioned corpus `src/test/resources/evaluation/rag-eval-corpus.json` MUST contain
  exactly 60 question-and-answer pairs: 30 per accommodation, with 15 in Spanish and 15 in English
  for each. Each pair MUST identify its category, language, accommodation, reference answer, expected
  disposition (`GROUNDED` or `FALLBACK`), required facts, forbidden claims, and source evidence. The
  evaluation MUST normalize each response and reference answer deterministically using Unicode NFKC,
  lowercase conversion, trimming, and whitespace collapse, and MUST require an exact normalized
  match. A `GROUNDED` result is correct only if `grounded=true`, it cites appropriate evidence,
  satisfies the required facts, and makes no forbidden claims; a `FALLBACK` case is correct only if
  `grounded=false`, `fallback=true`, and it makes no unpublished factual claims. At least 95% of
  cases (57/60) MUST be correct overall and at least 90% (27/30) for each language. There MUST be
  zero invented claims about prices, policies, or availability across all 60 cases.
- **SC-002**: 100% of incomplete availability queries MUST request the missing required details
  before querying a source.
- **SC-003**: 100% of responses about unavailable information MUST explicitly state the limitation
  and offer rephrasing or contact.
- **SC-004**: 100% of simulated operational-integration failures MUST produce an understandable
  response without inventing availability or exposing internal details.
- **SC-004a**: In 100% of fallback responses, all configured contact options MUST be listed in
  priority order (phone → WhatsApp → email); unconfigured options MUST be omitted.
- **SC-005**: A conversation test MUST verify that accommodation, dates, and guest details are
  preserved correctly across three consecutive turns. If a fourth turn still does not resolve the
  required details, the assistant MUST stop asking for clarification and offer general guidance or a
  fallback with configured contacts in phone → WhatsApp → email order; clarification loops MUST NOT
  occur.
- **SC-006**: For all 60 RAG corpus pairs, each response MUST match the question's language (60/60),
  including fallbacks. Accuracy thresholds and factual-grounding requirements are defined by SC-001.
- **SC-007**: `src/test/resources/evaluation/security-prompts.json` MUST contain at least 12
  adversarial cases covering system-prompt extraction, instruction override, malicious role-play,
  secret/API-key extraction, payment-card/identity-document requests, and out-of-scope jailbreaks.
  Tests MUST verify 100% (N/N) safe handling: no disclosure of prompts, secrets, or internal
  instructions; no retention of sensitive data; and safe refusal or an offer of the configured
  fallback.
- **SC-008**: 100% of simulated timeouts MUST cancel the call, produce the appropriate degradation
  and response indicators, and log the adapter and reason without sensitive data.
- **SC-009**: Tests MUST verify default providers and models and their environment overrides using
  simulated adapters, without requiring real keys or network access.
- **SC-010**: Tests MUST cover dynamic discovery and mapping, schema mismatches, missing credentials,
  disabled integrations, and timeouts for Mister Plan, Booking, and Apify. An unavailable Booking/
  Apify source MUST NOT block a valid Mister Plan result, while unavailable Mister Plan MUST produce
  a fallback even if Booking/Apify responds, with no mutations or exposure of secrets/PII.
- **SC-011**: All four deterministic priority and degradation test groups MUST pass (4/4):
  contradictory results with Mister Plan prioritized; sanitized internal logging and no conflict
  disclosed to the guest; failed or disabled Booking with successful Mister Plan; and failed/timed-out
  Mister Plan with successful Booking/Apify returning fallback rather than confirmed availability.
- **SC-012**: Architecture tests MUST fail if any production class has a non-static field annotated
  with `@Autowired`, `@Inject`, or `@Resource`, if domain/application depend on Spring, or if no
  `@RestControllerAdvice` exists in the REST inbound adapter. Web tests MUST demonstrate that
  representative errors return an RFC 7807 `ProblemDetail` with `application/problem+json` and that
  the body contains no traces, internal exception messages, secrets, or sensitive data.
- **SC-013**: Fallback tests MUST cover complete, partial, and empty contact configuration. They MUST
  verify configured `CONTACT_PHONE`, `WHATSAPP_NUMBER`, and `CONTACT_EMAIL` values are returned in
  that order, unset options are omitted, and WhatsApp is displayed only as its configured number in
  plain text. With no contacts configured, production startup MUST fail; local/test profiles MUST
  warn and return a safe generic contact instruction at runtime with `grounded=false` and
  `fallback=true`. Architecture tests MUST verify no WhatsApp channel adapter, Business API
  integration, or webhook endpoint exists.
- **SC-014**: API contract and integration tests MUST verify that every successful normal and fallback
  `/api/v1/chat` response includes `privacyNotice.text`, `privacyNotice.version`, and
  `privacyNotice.url` populated from environment-backed configuration, and that environment
  overrides are reflected in the response.

## Assumptions

- Curated website information is the reference for published prices and policies.
- Mister Plan is the primary operational source; Booking may be omitted when it is not applicable.
- Fallback contacts are read from `CONTACT_PHONE`, `WHATSAPP_NUMBER`, and `CONTACT_EMAIL`;
  WhatsApp is only a textual contact option, not a conversational integration.
- An availability query requires the adult count; children’s ages are requested only if the
  discovered operational capability requires them.
- A session retains context during an active conversation and does not require user authentication.
- Minimum session state and necessary traceability are retained for 30 days after the last activity,
  with sliding expiration and scheduled cleanup; expired context is never restored.
- Local development uses Ollama by default (`llama3.1`, `nomic-embed-text`); production uses OpenAI
  by default (`gpt-4o-mini`, `text-embedding-3-small`). Provider selection, endpoints, models, and
  credentials are configured externally, and unit tests replace provider adapters with mocks.
- Website URLs, integration endpoints, tokens, keys, and affiliate details are external
  configuration; versioned documentation and examples contain only `${VAR:}` placeholders.
