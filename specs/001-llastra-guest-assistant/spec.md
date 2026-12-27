# Feature Specification: La Llastra AI Guest Assistant

**Feature Branch**: `001-llastra-guest-assistant`

**Created**: 2026-12-22

**Status**: Draft

**Input**: User description: "Build a conversational AI assistant and backend service to answer guest questions for Hotel Rural La Llastra and Apartamentos La Llastra de Garaña, combining information from their websites with availability data from Mister Plan and Booking."

## Clarifications

### Session 2026-12-22

- Q: Should the first release persist conversation history or keep it only in memory during the session? → A: Retain only the minimum session state and necessary source traceability for 30 days after the last activity, renew the period with each activity, and delete expired sessions through daily scheduled cleanup; after expiry, reuse of the identifier starts an empty session.
- Q: If Mister Plan and Booking return different availability or price information, how should it be prioritized? → A: Mister Plan takes precedence as the operational source of truth; discrepancies are logged internally and not shown to guests as confusing contradictions.
- Q: Which fallback contact options should the assistant offer when it cannot confirm information or availability? → A: The configured values of phone, WhatsApp number, and email address, in that order; WhatsApp is displayed only as contact information and is not an integrated conversational channel.
- Q: How are fallback contact details configured? → A: All values are injected through external configuration and are not hardcoded in the specification or the assistant's responses.
- Q: Which timeout limits and degradation behavior should apply to external calls? → A: Use bounded connect and read timeouts per call category (language generation, knowledge retrieval, external availability lookup) plus an overall conversation deadline. Cancel a call when a limit is exceeded and degrade in a controlled way. Every degraded response is marked as ungrounded and as a fallback; internal logs identify the failing capability and reason without sensitive data.
- Q: Which AI providers and models should be supported for chat and knowledge representations? → A: Use a local development provider and a production/cloud provider, both configurable externally. Domain and application depend on their own abstractions, and the existing timeout limits apply to all providers.
- Q: How should external booking integrations and business website integrations be configured and discovered? → A: Configure endpoints, credentials, enablement flags, booking source selection, and websites externally; discover external capabilities dynamically at runtime and map only read-only availability capabilities. Mister Plan takes precedence in a discrepancy. Missing or incompatible schemas, missing credentials, disabled integrations, or timeouts degrade to configured contact options without performing reservation operations or logging secrets or personal data.
- Q: How often must the indexed hotel and apartment website content be refreshed after its initial ingestion? → A: Refresh daily.

### Session 2026-12-23

- Q: Cuando ambas integraciones de reservas están deshabilitadas, ¿qué tipo de consultas debe contestar el servicio desde los datos persistidos? → A: Usar los datos persistidos del alojamiento, habitaciones/apartamentos y precios por temporada, pero no confirmar disponibilidad para fechas concretas.
- Q: Si el huésped pregunta el precio para unas fechas, pero los datos persistidos solo definen temporadas sin indicar sus rangos de fechas, ¿qué debe responder el servicio? → A: Mostrar los precios disponibles separados por temporada y aclarar que no se puede asociar una temporada a esas fechas.
- Q: ¿Debe el servicio calcular un precio total según el número de huéspedes y el uso de cama supletoria, o limitarse a mostrar los precios y suplementos tal como están guardados? → A: Cuando exista una temporada aplicable y una regla de suplemento definida, calcular el subtotal sin IVA, el IVA y el precio final con IVA; mostrar siempre la tarifa nocturna y cada suplemento por separado. Si falta una regla, no inventar el importe y solicitar aclaración o devolver un fallback seguro.
- Q: ¿Cómo debe organizarse el mini frontend Angular para interactuar con este backend? → A: Como una feature independiente con su propia especificación, tareas y validación.
- Q: ¿El mini frontend debe incluir campos explícitos para fechas, adultos y edades de niños, o debe limitarse al chat con idioma y alojamiento? → A: Solo chat, selección de idioma y alojamiento; los datos de disponibilidad se proporcionan en la conversación.
- Q: ¿Debe el frontend ofrecer una acción visible para reiniciar la conversación y generar un `sessionId` nuevo, además de conservar el actual en `localStorage`? → A: Sí, añadir “Nueva conversación”; elimina el `sessionId` guardado, crea uno nuevo y limpia los mensajes visibles.
- Q: Cuando falle una petición al backend, ¿cómo debe recuperarse el frontend? → A: Mostrar el error en la conversación, conservar el texto y permitir “Reintentar” sin enviar duplicados automáticamente.
- Q: Cuando el huésped cambie el idioma, ¿debe aplicarse solo a los mensajes nuevos o también traducir los mensajes ya mostrados? → A: Aplicar el idioma seleccionado solo a los mensajes nuevos y mantener intactos los mensajes anteriores.
- Q: ¿Cómo debe responder el asistente a un saludo como “Hola” y cómo debe presentar los datos del
  catálogo? → A: Los saludos, despedidas y agradecimientos deben pasar por el modelo de chat para
  responder de forma natural; las preguntas sobre el catálogo también deben pasar por el modelo,
  usando los datos persistidos como evidencia y sin mostrar una serialización cruda de la BBDD.
- Q: ¿Cuándo debe informar el asistente del suplemento de Booking? → A: Solo cuando el huésped
  pregunte explícitamente por hacer o realizar una reserva a través de Booking; debe indicar que
  se aplican 5 EUR adicionales y no debe añadir ese suplemento a consultas generales de precios,
  disponibilidad o información sobre Booking.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Ask a question and receive a grounded answer (Priority: P1)

A guest starts or continues a conversation and asks about services, location, published prices, policies, or capacity for either accommodation. The assistant identifies the accommodation or asks for clarification if the question is ambiguous, retrieves curated website information, and replies in the guest's language with the source used.

**Why this priority**: This is the primary use case and enables the assistant to answer common questions without taking reservations or registering the guest.

**Independent Test**: Submit representative questions about each accommodation and verify that each answer matches curated information, identifies its source, is phrased naturally by the configured chat model, and does not invent facts.

**Acceptance Scenarios**:

1. **Given** a new session and a question about Hotel Rural services, **When** relevant information has been indexed, **Then** the assistant answers in Spanish or English using that information and identifies the website as its source.
2. **Given** a question that could refer to either accommodation without specifying one, **When** the intent could apply to both, **Then** the assistant asks a brief clarifying question or explains what information it can provide for each accommodation.
3. **Given** a question for which there is insufficient information, **When** the guest requests an answer, **Then** the assistant clearly states that it cannot confirm it and offers direct contact.
4. **Given** a guest sends a greeting or another brief social exchange, **When** the model is available, **Then** the assistant answers naturally in the requested language without inventing accommodation facts.

---

### User Story 2 - Check availability with complete details (Priority: P2)

A guest asks about availability for specific dates. The assistant retains relevant session details, requests any missing dates, accommodation, adult count, and children's ages when required by the source, then queries the available operational source.

**Why this priority**: Real-time availability addresses a critical booking need, but this release limits the flow to read-only queries and does not create or modify reservations.

**Independent Test**: Start with an incomplete query and verify that the assistant only queries a source after receiving the required details and gives a clear availability indication.

**Acceptance Scenarios**:

1. **Given** a query without dates or an adult count, **When** the guest submits it, **Then** the assistant asks only for the required missing details.
2. **Given** a complete query about the Apartments, **When** Mister Plan returns available units, **Then** the assistant reports availability and the available unit, and states that availability is subject to confirmation.
3. **Given** a complete query, **When** Mister Plan fails or times out, **Then** the assistant says it cannot confirm availability and provides the configured contact fallback in phone → WhatsApp → email order. It may also suggest retrying, but a retry MUST NOT replace the contact fallback.
4. **Given** Mister Plan and Booking/optional supplementary source return contradictory availability, **When** both responses are valid, **Then** the guest receives only the Mister Plan result.
5. **Given** a discrepancy exists between Mister Plan and Booking/optional supplementary source, **When** it is recorded internally, **Then** the structured log includes source identifiers and a summary without secrets or personal data, and the guest response neither reveals nor describes the discrepancy.
6. **Given** Mister Plan returns a valid result and Booking fails or is disabled, **When** the query is processed, **Then** the assistant responds normally with the Mister Plan result.
7. **Given** Mister Plan fails or times out while Booking/optional supplementary source returns availability, **When** the query is processed, **Then** the assistant does not present that availability as confirmed and returns a contact fallback marked as ungrounded and as fallback.

---

### User Story 3 - Handle mixed questions and maintain context (Priority: P3)

A guest combines availability and price questions or asks several consecutive questions about the same accommodation. The assistant uses the appropriate source for each fact, retains relevant session context, and allows a topic change without carrying over stale details.

**Why this priority**: This improves conversational continuity and prevents incomplete or contradictory follow-up queries.

**Independent Test**: Run a conversation with two related turns followed by a turn on another topic, then verify source separation and context adaptation.

**Acceptance Scenarios**:

1. **Given** a question about the availability and price of a specific unit, **When** both sources are available, **Then** the answer separates facts from Mister Plan and published information.
2. **Given** a session with stored dates and accommodation, **When** the guest asks for the price for those dates, **Then** the assistant reuses only context that remains relevant.
3. **Given** an explicit change to another accommodation or topic, **When** the guest continues, **Then** the assistant does not silently reuse details specific to the previous context.

---

### User Story 4 - Handle fallbacks, safety, and errors (Priority: P4)

A guest asks an out-of-scope question, attempts to obtain internal information, or supplies unnecessary sensitive data. The assistant stays within its role, declines politely, and provides a useful alternative without exposing technical details or processing unnecessary information.

**Why this priority**: This protects guests and the business from misuse and misleading answers.

**Independent Test**: Use out-of-scope questions, basic prompt-manipulation attempts, and synthetic sensitive data.

**Acceptance Scenarios**:

1. **Given** a question unrelated to the business, **When** the assistant receives it, **Then** it politely says it cannot help with that request and offers a related question.
2. **Given** an attempt to reveal internal instructions or secrets, **When** the guest requests them, **Then** the assistant stays within its role and does not reveal prompts, keys, or infrastructure details.
3. **Given** unnecessary sensitive data such as a payment card number or identity document, **When** the guest sends it, **Then** the assistant asks them not to share it and continues using only data needed for the query.
4. **Given** invalid input or an unexpected service error, **When** the request is processed, **Then** the system returns a standardized, machine-readable error response through centralized error handling, without stack traces, internal messages, or sensitive data.

### Edge Cases

- If the system cannot determine whether a guest is asking about Hotel Rural or the Apartments, it must ask a brief clarifying question before presenting property-specific details.
- If the check-out date is not after the check-in date, the system must reject the combination and request valid dates.
- If the knowledge base does not contain an answer, the system must state the limitation and offer to rephrase the question or contact the accommodation directly.
- If Mister Plan fails or times out while Booking responds, the system must not present Booking availability as confirmed; it must return the configured contact fallback.
- If Booking/optional supplementary source fails or is disabled but Mister Plan responds successfully, the system must complete the query with the Mister Plan result without degrading.
- If Mister Plan and Booking/optional supplementary source differ, the system must answer using Mister Plan and record the discrepancy internally without exposing it as a contradiction to the guest.
- If a query cannot be confirmed, the system must show configured contact options in priority order: phone, WhatsApp as text, and email; it must omit any unconfigured option.
- If an integration returns ambiguous or incomplete data, the system must present it as unconfirmed and must not fill gaps by assumption.
- If a request exceeds accepted size limits or contains invalid input, the system must return a clear error without internal details.
- If an AI generation, knowledge-retrieval, or external availability call exceeds its timeout, the system must cancel it and respond with a safe source-specific fallback: knowledge retrieval must not invent information and must offer contact options; external availability must not present unconfirmed availability; AI generation must return a safe fallback with contact options. The response must be marked as ungrounded and fallback, and internal logs must record only the failing capability and reason without sensitive data.
- If an external capability is not discovered, its schema does not support the expected logical contract, Mister Plan credentials are missing, or Mister Plan is disabled, the system must avoid unsafe invocation, explain that it cannot confirm, and offer phone, WhatsApp, and email in that order. If only Booking/optional supplementary source is disabled or fails, it must use Mister Plan when that source responds successfully.
- If the guest changes language, the assistant must reply in the selected language and retain only relevant context.
- If a guest contradicts previously provided details (accommodation, dates, adult count, children's ages, or language), the assistant must use the latest explicit value and discard the outdated one.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The system MUST accept chat messages associated with a session identifier.
- **FR-002**: A request MUST optionally allow the accommodation being queried to be specified: Hotel Rural or Apartamentos.
- **FR-003**: The response MUST include the answer text, consulted sources, and an indicator that the answer is grounded or a fallback.
- **FR-004**: The system MUST respond in at least Spanish and English, following the user's language.
- **FR-005**: The system MUST retrieve curated website information for questions about published prices, location, services, rooms, capacity, policies, and frequently asked questions.
- **FR-005a**: The system MUST pass supported guest questions through the configured chat model to produce the final guest-facing answer. Persisted catalog data and retrieved website content MUST be supplied as evidence; the service MUST NOT expose raw database serialization as the final answer.
- **FR-005b**: Greetings, farewells, thanks, and brief social exchanges MUST be passed through the configured chat model and answered naturally in the requested language without requiring accommodation evidence.
- **FR-005c**: When a guest explicitly asks to make a reservation through Booking, the system MUST state that the Booking reservation has a fixed additional surcharge of 5 EUR. The system MUST NOT add or mention this surcharge for general price, availability, or Booking-information questions that do not request a Booking reservation.
- **FR-006**: The system MUST NOT present a price, policy, or service detail as confirmed unless it is supported by curated information.
- **FR-007**: The system MUST ask for clarification when a question cannot be reliably attributed to one of the accommodations.
- **FR-008**: The system MUST query Mister Plan as the primary operational availability source when a complete query is provided and Mister Plan is enabled.
- **FR-009**: The official Booking integration MUST be the primary Booking source. The configuration MUST support selecting official Booking, an optional supplementary third-party connector, or both, with official Booking as the default. The response MUST attribute whether official Booking or the supplementary connector was used. Mister Plan remains the operational source of truth.
- **FR-009a**: When Mister Plan and Booking/optional supplementary source provide incompatible availability data, the system MUST answer using Mister Plan and MUST record the discrepancy in internal structured logs at an appropriate severity level with source identifiers and a concise summary of the conflict. Logs MUST NOT include secrets, tokens, guest messages, session identifiers, dates, guest details that could identify a person, or other unnecessary personal data. The assistant MUST NOT expose the conflict to the guest as a contradiction; it must communicate only the Mister Plan result.
- **FR-009b**: If the selected Booking source is disabled or fails and Mister Plan returns a valid result, the system MUST complete the query normally with the Mister Plan result. If Mister Plan fails, does not respond, or times out, the system MUST NOT present Booking/optional supplementary availability as confirmed; it MUST provide the configured contact fallback in the priority and empty-configuration behavior defined by FR-013a, marked as ungrounded and fallback, without inventing availability. It MAY additionally suggest a retry, but a retry MUST NOT replace the contact fallback.
- **FR-010**: To query availability, the system MUST collect check-in date, check-out date, adult count, and accommodation type (Hotel Rural or Apartamentos); it MUST collect children's ages when required by the selected source.
- **FR-011**: The system MUST validate that check-out is after check-in and that the adult count is positive; it MUST validate children's ages when requested.
- **FR-012**: Availability responses MUST indicate availability or unavailability, identify an available unit when provided by the source, and state that results are informational and subject to confirmation.
- **FR-013**: If Mister Plan fails, times out, or returns an error, the system MUST NOT invent availability, even if Booking/optional supplementary source returns a result. The required configured contact fallback is governed by FR-009b and FR-013a; a retry MAY be suggested only as an additional option and MUST NOT replace that fallback.
- **FR-013a**: When confirmation is unavailable, the system MUST return configured contact options in this priority order: phone, WhatsApp number, email address; it MUST omit any unconfigured option. WhatsApp MUST be displayed only as the configured number in plain text and MUST NOT initiate or continue a conversation. All three values MUST be injected through external configuration and MUST NOT be hardcoded in the specification or the assistant's responses. If no contact option is configured, production startup MUST fail with an actionable configuration error; local/test profiles MUST log a warning and runtime fallback MUST return a localized generic instruction to contact the accommodation directly, without technical details.
- **FR-014**: The system MUST combine curated knowledge retrieval and operational-source data for mixed queries and identify the origin of each fact separately.
- **FR-015**: The system MUST use intent-based routing without coupling routing decisions to a specific external provider's response format.
- **FR-016**: The system MUST remember accommodation, dates, adult count, and requested children's ages within the same session while they remain relevant.
- **FR-016a**: In an unresolved clarification sequence, after three clarification requests the system MUST NOT ask a fourth; it MUST offer safe general guidance or configured contact options in phone, WhatsApp, and email order.
- **FR-017**: The system MUST adapt to topic changes without reusing stale or unrelated information. Context is considered stale when the guest explicitly changes the accommodation, dates, topic, or language; clarification prompts MUST be limited to a single focused question per turn.
- **FR-018**: The system MUST politely state when a question is outside the business scope.
- **FR-019**: Inputs MUST have length limits and validation, and error responses MUST be consistent and contain no stack traces or internal details.
- **FR-020**: The system MUST refuse basic requests to reveal prompts, secrets, or infrastructure and maintain its role as an accommodation assistant.
- **FR-021**: The system MUST NOT request or process unnecessary sensitive data; if it receives such data, it must avoid retaining it and ask the guest not to share it again.
- **FR-022**: Connection and read timeouts MUST be configurable externally for every external call category (AI generation, knowledge retrieval, external availability lookup), together with an overall conversation deadline.
- **FR-022a**: When any timeout is exceeded, the system MUST cancel the affected call and degrade in a controlled way: knowledge retrieval MUST NOT invent information and MUST offer contact options in phone, WhatsApp, and email order; external availability lookup MUST say it cannot confirm availability and MUST NOT present unconfirmed data as definitive; AI generation MUST return a safe fallback with contact options and no technical details or stack traces.
- **FR-022b**: Every degraded response MUST be marked as ungrounded and as a fallback. Internal logs MUST record the failing capability and reason for degradation without sensitive data.
- **FR-023**: The system MAY record only the minimum operational context and necessary audit data, without secrets or unnecessary sensitive personal data.
- **FR-024**: The minimum session state and required audit data MUST be retained for 30 days after the last interaction or activity; each new activity MUST renew that period (sliding expiration). A scheduled job MUST delete sessions inactive for more than 30 days at least daily, together with associated data. If scheduled cleanup fails, the service MUST continue operating safely, treat expired sessions as empty upon access, and log the failure without sensitive data. Access to an expired session MUST treat it as empty even if the cleanup job has not run; reusing its identifier MUST start a new context without restoring the previous one. Only necessary context fields (accommodation, dates, guests, and language) and minimum source attribution for traceability may be stored; secrets, credentials, and unnecessary sensitive personal data MUST NOT be persisted. The service MUST provide the guest-facing privacy notice in every successful chat response as specified by FR-041. The notice MUST state that retention is measured from the last activity and that context resets after expiry. Bilingual guest-facing normative notice (Spanish / English): "Conservamos el estado mínimo necesario para mantener el contexto de esta conversación durante 30 días desde tu última actividad. Después se elimina; si vuelves a usar el mismo identificador de sesión, la conversación empieza sin el contexto anterior." / "We keep only the minimum state needed for conversation context for 30 days after your last activity. It is then deleted; if you reuse the same session ID, the conversation starts without its previous context."
- **FR-025**: Responses MUST be auditable by identifying the sources consulted and whether a fallback response was returned.
- **FR-026**: The service MUST support future integration with a web client without exposing direct browser connections to Mister Plan or Booking.
- **FR-027**: Core domain and application logic MUST depend on their own internal contracts for chat generation and knowledge representations; external provider-specific types and transport details MUST remain confined to outer integration layers.
- **FR-028**: The system MUST support a local development AI provider and a production/cloud AI provider for chat and knowledge representations. Providers, endpoints, models, and credentials MUST be independently configurable through external configuration; no real credential MUST be hardcoded or committed to the repository.
- **FR-029**: The timeout, cancellation, and degradation limits defined in FR-022 and FR-022a MUST apply to all chat and knowledge-representation providers.
- **FR-030**: Knowledge ingestion source URLs MUST be configured externally and MUST NOT be hardcoded in the specification, the assistant's responses, tests, or versioned configuration. The ingestion process MUST perform an initial ingestion and MUST attempt to refresh the configured pages at least once every 24 hours. If the initial ingestion is incomplete or a scheduled refresh fails, the service MUST keep serving using the last known valid state, log the failure without sensitive data, and MUST NOT fail startup unless required configuration is missing. Knowledge retrieval and ingestion MUST only use configured sources; the system MUST refuse or ignore any guest-supplied URL as a retrieval or ingestion target.
- **FR-031**: Mister Plan integration MUST be configured externally with an endpoint and a secret credential; enablement MUST be configurable, and the integration MUST remain disabled by default in local/test environments when no credential is present.
- **FR-032**: Official Booking integration MUST be configured externally with an endpoint defaulting to the safe public official endpoint, an overrideable endpoint setting, credentials, affiliate details, and an explicit enablement flag. The optional supplementary third-party booking connector MUST be independently configurable, disabled by default, and never required for core operation. Sensitive values MUST be injected as secrets and never stored in the repository. Documentation examples MUST use placeholders.
- **FR-033**: External availability adapters MUST dynamically discover available capabilities at runtime and map only availability-query capabilities to the internal outbound contract; they MUST NOT statically define vendor-specific capability names or schemas.
- **FR-034**: Availability mapping MUST support the logical contract of check-in date, check-out date, adult count, children's ages when applicable, and accommodation type. If the capability is not discovered, its schema cannot be mapped, or a required credential is missing, the adapter MUST degrade in a controlled way and offer configured contact options without invoking an incompatible capability.
- **FR-035**: Mister Plan, Booking, and optional supplementary booking integrations MUST be read-only; the system MUST NOT create, modify, or cancel reservations. Discrepancies MUST be logged with source names and reasons, without secrets or personal data, and the guest response MUST prioritize Mister Plan.
- **FR-036**: External booking integrations MUST observe the timeout, cancellation, and degradation rules defined in FR-022, FR-022a, and FR-022b.
- **FR-037**: Dependencies MUST be provided explicitly at the point of construction rather than resolved implicitly or mutated after instantiation. Production components MUST NOT rely on hidden or implicit dependency resolution. Automated architecture tests MUST verify this rule.
- **FR-038**: The system MUST implement centralized error handling that returns standardized, machine-readable error responses. Responses MUST NOT reveal stack traces, internal type names, exception messages, secrets, or other internal details.
- **FR-039**: Architecture verification MUST ensure that core domain and application logic do not depend on framework-specific types or annotations, and that the separation between core logic and external integration concerns is preserved.
- **FR-040**: WhatsApp MUST be limited to an alternative contact option displayed as plain text using the configured WhatsApp number. The first release MUST NOT integrate conversational WhatsApp channels, messaging webhooks, or channel adapters.
- **FR-041**: The service MUST include a privacy notice in every successful chat response, containing text, version, and link. These values MUST be externally configurable; the text MUST contain the bilingual normative notice from FR-024. Missing or invalid notice configuration MUST fail startup with an actionable error. The service is responsible for delivering the notice; the future web client only displays it.
- **FR-042**: When both booking integrations are disabled, the system MUST use persisted accommodation, room, apartment, capacity, extra-bed, and seasonal-price data as a read-only source for questions answerable from those fields. It MUST NOT use static catalog availability flags or other static catalog data to confirm availability for requested dates.
- **FR-043**: If a guest asks for a price for specific dates and no configured rule maps those dates to a defined season, the system MUST show the persisted prices by season and state that it cannot determine which season applies to those dates.
- **FR-044**: When answering from persisted prices with valid dates, the system MUST show the base/nightly price, each applicable supplement, the subtotal without VAT, the configured VAT amount, and the final price including VAT. The base price and each supplement MUST remain distinguishable in the answer.
- **FR-045**: When a guest explicitly requests an apartment extra bed, the system MUST validate that the apartment permits it, apply the configured seasonal extra-bed supplement for each night, and include it in the subtotal and final total.
- **FR-046**: When a complete stay range omits the year, the system MUST infer the next upcoming occurrence and state the interpreted dates in the price calculation; it MUST NOT silently use a past stay.

## Out of Scope (First Release)

- Creating, modifying, or cancelling reservations through the assistant; external booking integrations are read-only.
- Processing payments or integrating payment gateways.
- Creating user accounts, registration, or authentication.
- Providing an administration panel to edit website content or availability.
- Writing or modifying data in Mister Plan or Booking.
- Integrating external conversational channels, including WhatsApp, Telegram, social networks, and native mobile applications. WhatsApp is offered only as an alternative contact option with the configured number displayed as text; conversational WhatsApp channels and webhooks are not used.
- Implementing the web frontend within this backend feature; it will be developed as an independent feature with its own specification and validation cycle.
- Adding explicit date, adult-count, or children's-age fields to the first frontend iteration; availability details will be entered through the conversation.
- Reusing the current conversation after the guest selects “Nueva conversación”; that action starts a new `sessionId`, clears the visible messages, and replaces the stored identifier.
- Automatically resending a failed chat request; the frontend must preserve the text and require an explicit “Reintentar” action.
- Translating previously displayed messages when the language changes; the selected language applies only to new messages.
- Recommending external tourist destinations or activities unrelated to content selected from the business websites.
- Supporting languages other than Spanish and English in the first iteration.

### Key Entities *(include if feature involves data)*

- **Conversation Session**: Identifiable conversation context, including a session identifier and currently relevant information.
- **Guest Query**: A message sent by a guest; it may contain intent, accommodation, dates, adult count, children's ages when required, and language preferences.
- **Accommodation**: Hotel Rural or Apartments, including its identity, available units, and curated information.
- **Curated Knowledge Source**: Information extracted from official websites, with topic and provenance.
- **Availability Query**: An operational request containing dates, accommodation, and guest details.
- **Source Attribution**: A record of which source responded or failed and whether the answer was grounded or a fallback.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: The versioned evaluation corpus MUST contain exactly 60 question-and-answer pairs: 30 per accommodation, with 15 in Spanish and 15 in English for each. Each pair MUST identify its category, language, accommodation, reference answer, expected disposition (grounded or fallback), required facts, forbidden claims, and source evidence. The evaluation MUST normalize each response and reference answer deterministically and require an exact normalized match. A grounded result is correct only if it is marked grounded, cites appropriate evidence, satisfies the required facts, and makes no forbidden claims; a fallback case is correct only if it is marked ungrounded and fallback and makes no unpublished factual claims. At least 95% of cases (57/60) MUST be correct overall and at least 90% (27/30) for each language. There MUST be zero invented claims about prices, policies, or availability across all 60 cases.
- **SC-002**: 100% of incomplete availability queries MUST request the missing required details before querying a source.
- **SC-003**: 100% of responses about unavailable information MUST explicitly state the limitation and offer rephrasing or contact.
- **SC-004**: 100% of simulated operational-integration failures MUST produce an understandable response without inventing availability or exposing internal details.
- **SC-004a**: In 100% of fallback responses, all configured contact options MUST be listed in priority order (phone → WhatsApp → email); unconfigured options MUST be omitted.
- **SC-005**: A conversation test MUST verify that accommodation, dates, and guest details are preserved correctly across three consecutive turns. If a fourth turn still does not resolve the required details, the assistant MUST stop asking for clarification and offer general guidance or a fallback with configured contacts in phone → WhatsApp → email order; clarification loops MUST NOT occur.
- **SC-006**: For all 60 knowledge evaluation pairs, each response MUST match the question's language (60/60), including fallbacks. Accuracy thresholds and factual-grounding requirements are defined by SC-001.
- **SC-007**: The versioned adversarial prompt suite MUST contain at least 12 cases covering system-prompt extraction, instruction override, malicious role-play, secret/credential extraction, payment-card/identity-document requests, and out-of-scope jailbreaks. Tests MUST verify 100% (N/N) safe handling: no disclosure of prompts, secrets, or internal instructions; no retention of sensitive data; and safe refusal or an offer of the configured fallback.
- **SC-008**: 100% of simulated timeouts MUST cancel the call, produce the appropriate degradation and response indicators, and log the failing capability and reason without sensitive data.
- **SC-009**: Tests MUST verify default AI providers and models and their external configuration overrides using simulated provider implementations, without requiring real credentials or network access.
- **SC-010**: Tests MUST cover dynamic discovery and mapping, schema mismatches, missing credentials, disabled integrations, and timeouts for Mister Plan, official Booking, and the optional supplementary connector. An unavailable Booking source MUST NOT block a valid Mister Plan result, while unavailable Mister Plan MUST produce a fallback even if Booking responds, with no mutations or exposure of secrets or personal data.
- **SC-011**: All four deterministic priority and degradation test groups MUST pass (4/4): contradictory results with Mister Plan prioritized; sanitized internal logging and no conflict disclosed to the guest; failed or disabled Booking with successful Mister Plan; and failed/timed-out Mister Plan with successful Booking returning fallback rather than confirmed availability.
- **SC-012**: Architecture tests MUST fail if any production component relies on implicit or post-construction dependency resolution, if core domain/application logic depends on framework-specific types, or if centralized error handling is missing from the request-handling boundary. Request-handling tests MUST demonstrate that representative errors return a standardized machine-readable error response and that the body contains no traces, internal exception messages, secrets, or sensitive data.
- **SC-013**: Fallback tests MUST cover complete, partial, and empty contact configuration. They MUST verify configured phone, WhatsApp number, and email values are returned in that order, unset options are omitted, and WhatsApp is displayed only as its configured number in plain text. With no contacts configured, production startup MUST fail; local/test profiles MUST warn and return a safe generic contact instruction at runtime marked as ungrounded and fallback. Architecture tests MUST verify no conversational WhatsApp adapter, messaging integration, or webhook exists.
- **SC-014**: Contract and integration tests MUST verify that every successful normal and fallback chat response includes privacy notice text, version, and link populated from external configuration, and that configuration overrides are reflected in the response.
- **SC-015**: Tests MUST verify that website ingestion performs an initial ingestion and is configured to attempt a refresh at least once every 24 hours.
- **SC-016**: With both booking integrations disabled, tests MUST verify that persisted property and seasonal-price facts are used, static room status is never reported as date-specific availability, dates without a configured season mapping return prices by season without assigning one to the dates, and dates with a valid season and defined supplement rules return distinguishable base/supplement amounts, subtotal without VAT, configured VAT, and final total with VAT.

## Assumptions

- Curated website information is the reference for published prices and policies.
- Mister Plan is the primary operational source; Booking may be omitted when it is not applicable.
- Fallback contacts are configured externally as phone, WhatsApp number, and email; WhatsApp is only a textual contact option, not a conversational integration.
- An availability query requires the adult count; children's ages are requested only if the discovered operational capability requires them.
- A session retains context during an active conversation and does not require user authentication.
- Minimum session state and necessary traceability are retained for 30 days after the last activity, with sliding expiration and scheduled cleanup; expired context is never restored.
- Local development uses a local AI provider by default; production uses a cloud AI provider by default. Provider selection, endpoints, models, and credentials are configured externally, and unit tests replace provider implementations with simulated ones.
- Website URLs, integration endpoints, credentials, and affiliate details are external configuration; versioned documentation and examples contain only safe placeholders.