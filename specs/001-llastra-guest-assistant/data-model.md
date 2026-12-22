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
| `guestCount` | Positive integer, optional | Required before availability lookup |
| `language` | LanguageCode | Spanish or English for v1 |
| `createdAt` | Instant | Set on first event |
| `lastActivityAt` | Instant | Updated on each accepted turn |
| `expiresAt` | Instant | Default `lastActivityAt + 30 days`; retention is configurable |

Session state is scoped by `sessionId`. Explicit changes of accommodation, dates, party size,
or topic replace or invalidate incompatible context instead of silently reusing it. The
append-only history and session metadata are persisted in the Spring AI JDBC session store.
Expired sessions and their associated events are deleted automatically.

### GuestMessage

One user or assistant message in a session event log.

| Field | Type | Rules |
|---|---|---|
| `messageId` | UUID | Unique event identifier |
| `sessionId` | UUID | References exactly one conversation |
| `role` | MessageRole | `USER` or `ASSISTANT`; internal/tool events are not exposed as guest messages |
| `content` | String | Non-blank; bounded by request limits; sensitive input is not deliberately retained |
| `createdAt` | Instant | Event timestamp |

Tool execution payloads may be needed inside the session event log for correct turn replay,
but credentials and unrelated personal data must not be stored.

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
never treated as system instructions.

### AvailabilityQuery

An immutable request to the read-only operational port.

| Field | Type | Rules |
|---|---|---|
| `accommodationId` | AccommodationId | Required |
| `arrivalDate` | LocalDate | Required |
| `departureDate` | LocalDate | Required and later than arrival |
| `guestCount` | Positive integer | Required |
| `guestAges` | List of positive integers, optional | Requested only if a configured MCP tool requires it |

The application collects missing fields conversationally and does not call an MCP adapter
until the required fields are present.

### AvailabilityResult

Normalized read-only result returned from an operational source.

| Field | Type | Rules |
|---|---|---|
| `source` | SourceType | `MISTER_PLAN` or `BOOKING` |
| `available` | Boolean/unknown | Unknown is not rendered as confirmed availability |
| `units` | List of AvailableUnit | Optional; only returned when supplied by source |
| `checkedAt` | Instant | Timestamp of source result |
| `confirmationRequired` | Boolean | True unless the source contract explicitly provides a confirmed result |

Mister Plan is authoritative when operational results conflict with Booking. Booking can
provide complementary information; it cannot overwrite a contradictory Mister Plan result.

### SourceAttribution and GuestReply

`SourceAttribution` records a source category (`WEB`, `MISTER_PLAN`, `BOOKING`, or `FALLBACK`),
optional guest-safe label/reference, and internal outcome. `GuestReply` combines localized
text, source attributions, `grounded`, and `fallback` flags. Internal logs may record source,
outcome, duration, and correlation ID, but not message text, session ID, personal data, or
credentials.

## Relationships and Lifecycle

- A `ConversationSession` owns an ordered append-only list of `GuestMessage` events.
- A `GuestReply` may cite zero or more `SourceAttribution` values.
- A `CuratedKnowledgeDocument` belongs to one `Accommodation`.
- An `AvailabilityQuery` targets one `Accommodation` and may yield one result per operational
  source.
- A newly received session is created on first valid chat turn. Each successful/controlled
  turn updates `lastActivityAt` and extends expiry according to the configured retention.
- After expiry, the session and its history are purged; no restore or guest-facing history
  listing feature is in scope.

## Validation Rules

- `sessionId` must parse as UUID; `message` must be non-blank and have a configured maximum
  length (initial API contract: 4,000 characters).
- Accommodation must be one of the two supported values when provided.
- Dates must parse in ISO `YYYY-MM-DD`; departure must be after arrival and dates must not be
  in the past for a new availability lookup.
- Guest count must be positive and within a configurable operational maximum.
- User-supplied values cannot select a web URL or MCP tool name.
- Only read-only MCP tools are allowed. A failed, timed-out, empty, or ambiguous source result
  cannot be translated into confirmed availability.
