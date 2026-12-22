# Data Model: La Llastra AI Guest Assistant

The domain model uses immutable Java values and contains no Spring, Spring AI, HTTP, MCP, or
database types. Persistence mappings and provider-specific metadata stay in infrastructure.

## Entities and Value Objects

### ConversationSession

Represents one guest conversation and its retained context.

| Field | Type | Rules |
|---|---|---|
| `sessionId` | UUID | Required, high entropy, unique, opaque; supplied with each chat request |
| `accommodation` | AccommodationId, optional | `HOTEL_RURAL` or `APARTAMENTOS`; current relevant selection |
| `arrivalDate` | LocalDate, optional | Must precede departure date |
| `departureDate` | LocalDate, optional | Must follow arrival date |
| `adults` | Positive integer, optional | Required before availability lookup |
| `childrenAges` | List of non-negative integers, optional | Retained only when relevant to the selected source |
| `language` | LanguageCode | Spanish or English for v1 |
| `createdAt` | Instant | Set on first event |
| `lastActivityAt` | Instant | Updated on each accepted turn |
| `expiresAt` | Instant | `lastActivityAt + 30 days`; fixed sliding-retention period, refreshed on each activity |

Session state is scoped by `sessionId`. Explicit changes of accommodation, dates, party size,
or topic replace or invalidate incompatible context instead of silently reusing it. The
minimal session context is persisted through the outbound JDBC adapter, not an append-only
message/event store. A session is unavailable when inactivity exceeds 30 days, even if its row
has not yet been removed by the scheduled purge. Reusing an expired `sessionId` starts with
empty context. The scheduled job deletes expired session state and associated audit metadata
at least daily.

### GuestMessage

An in-memory user or assistant message used while processing a request. Message bodies are not
persisted as conversation history.

| Field | Type | Rules |
|---|---|---|
| `messageId` | UUID | Unique event identifier |
| `sessionId` | UUID | References exactly one conversation |
| `role` | MessageRole | `USER` or `ASSISTANT`; internal/tool events are not exposed as guest messages |
| `content` | String | Non-blank; bounded by request limits; not written to session persistence or logs |
| `createdAt` | Instant | Request-processing timestamp; not retained as a message event |

Sensitive input must be rejected or redacted before any persisted context update. Credentials,
API keys, payment data, identity-document data, and unrelated personal data must not be stored.

### SessionAuditRecord

Minimum traceability metadata associated with a session, retained only when needed to audit
source use and fallback behavior.

| Field | Type | Rules |
|---|---|---|
| `sessionId` | UUID | Opaque reference to the conversation session |
| `sourceId` | String | Stable source/provider category only; no request payload or credential |
| `outcome` | String | Grounded/fallback or integration outcome category |
| `createdAt` | Instant | Audit event timestamp; expires with session state |

Audit records must not include message bodies, MCP/Booking payloads, secrets, API keys, or
unnecessary personal data.

### Accommodation

The supported business property identity.

| Field | Type | Rules |
|---|---|---|
| `accommodationId` | AccommodationId | `HOTEL_RURAL` or `APARTAMENTOS` |
| `displayName` | String | Guest-facing localized display value |

Accommodation identities are stable and are used to scope source retrieval and availability
queries. The API maps the public values `hotel-rural` and `apartamentos` to these domain
identifiers.

### CuratedKnowledgeDocument

An indexed text passage extracted from an allowlisted official website page.

| Field | Type | Rules |
|---|---|---|
| `documentId` | UUID/string | Stable identifier for source passage and re-indexing |
| `accommodationId` | AccommodationId | Required metadata filter |
| `sourceUrl` | URI | Must match configured official host allowlist |
| `pageTitle` | String | Extracted title when available |
| `content` | String | Sanitized readable text; untrusted reference material |
| `language` | LanguageCode | Spanish or English where detected/curated |
| `contentHash` | String | Used to detect unchanged source material |
| `indexedAt` | Instant | Last successful indexing time |

Documents are split into bounded chunks and embedded through a Spring AI adapter. HTML
scripts, styles, forms, and other non-content elements are excluded. Retrieved content is
never treated as system instructions. Initial ingestion is followed by scheduled refresh
attempts at least once every 24 hours; unchanged content hashes avoid unnecessary re-indexing.

### AvailabilityQuery

An immutable request to the read-only operational port.

| Field | Type | Rules |
|---|---|---|
| `accommodationType` | AccommodationId | Required; `hotel-rural` or `apartamentos` |
| `checkIn` | LocalDate | Required |
| `checkOut` | LocalDate | Required and later than check-in |
| `adults` | Positive integer | Required |
| `childrenAges` | List of non-negative integers, optional | Requested only when the discovered capability requires it |

The application collects missing fields conversationally and does not call an MCP adapter
until the required fields are present. MCP tool schemas are discovered dynamically with
`tools/list`; provider-specific schema is not stored in the domain or hardcoded in application
logic.

### AvailabilityResult

Normalized read-only result returned from an operational source.

| Field | Type | Rules |
|---|---|---|
| `source` | SourceType | `MISTER_PLAN`, `BOOKING_OFFICIAL`, or `BOOKING_APIFY` |
| `available` | Boolean/unknown | Unknown is not rendered as confirmed availability |
| `units` | List of AvailableUnit | Optional; only returned when supplied by source |
| `checkedAt` | Instant | Timestamp of source result |
| `confirmationRequired` | Boolean | True unless the source contract explicitly provides a confirmed result |

Mister Plan is authoritative when operational results conflict with either Booking provider.
Official Booking is the primary Booking integration; Apify is optional and complementary. A
Booking result cannot overwrite a contradictory Mister Plan result.

### SourceAttribution and GuestReply

`SourceAttribution` records a source category (`WEB`, `MISTER_PLAN`, `BOOKING_OFFICIAL`,
`BOOKING_APIFY`, or `FALLBACK`),
optional guest-safe label/reference, and internal outcome. `GuestReply` combines localized
text, source attributions, `grounded`, and `fallback` flags. Internal logs may record source,
outcome, duration, and correlation ID, but not message text, session ID, personal data, or
credentials.

## Relationships and Lifecycle

- `GuestMessage` values exist only while processing a request; a `ConversationSession` does
  not own or persist an append-only message history.
- A `GuestReply` may cite zero or more `SourceAttribution` values.
- A `CuratedKnowledgeDocument` belongs to one `Accommodation`.
- An `AvailabilityQuery` targets one `Accommodation` and may yield one result per operational
  source.
- A newly received session is created on first valid chat turn. Each successful/controlled
  turn updates `lastActivityAt` and extends expiry according to the configured retention.
- After expiry, the minimum session context and associated audit metadata are deleted; no
  context restore or guest-facing history listing feature is in scope.

## Validation Rules

- `sessionId` must parse as UUID; `message` must be non-blank and have a configured maximum
  length (initial API contract: 4,000 characters).
- Accommodation must be one of the two supported values when provided.
- Dates must parse in ISO `YYYY-MM-DD`; departure must be after arrival and dates must not be
  in the past for a new availability lookup.
- `adults` must be positive and within a configurable operational maximum; supplied
  `childrenAges` values must be valid non-negative ages.
- User-supplied values cannot select a web URL or MCP tool name.
- Only dynamically discovered read-only MCP availability capabilities or the read-only Apify
  adapter may be called. A failed, timed-out, empty, incompatible, or ambiguous source result
  cannot be translated into confirmed availability.
