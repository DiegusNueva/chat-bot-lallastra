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
| `extraBed` | Boolean | Whether the guest explicitly requested an extra bed for the current pricing context |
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

### Persisted Property Catalog

The read-only catalog is stored in the shared PostgreSQL database and queried through a JDBC
outbound adapter. The domain/application boundary uses immutable Java records; SQL table names
and row mappings remain in infrastructure.

| Table / concept | Fields | Rules |
|---|---|---|
| `alojamiento` / Accommodation record | `id` integer PK, `nombre` string, `descripcion` string | Parent record for either a Hotel or Apartment |
| `hotel` / Hotel record | `id` integer PK/FK to `alojamiento.id` | One subtype record for the hotel accommodation |
| `habitacion` / Room record | `id` integer PK, `disponible` boolean, `tipo` string, `hotel_id` FK, `permite_cama_supletoria` boolean | `disponible` is static catalog data, not date-specific occupancy |
| `precio_habitacion` / Room seasonal rate | `habitacion_id` FK, `temporada`, `precio_base` decimal, `cama_supletoria` decimal | One row per room and season; `temporada` is `ALTA`, `MEDIA`, or `BAJA`; amounts are non-negative |
| `apartamento` / Apartment record | `id` integer PK/FK to `alojamiento.id`, `disponible` boolean, `capacidad` positive integer, `incremento_cuatro_personas` decimal, `permite_cama_supletoria` boolean | One subtype record per apartment; `disponible` is static catalog data, not date-specific occupancy |
| `precio_apartamento` / Apartment seasonal rate | `apartamento_id` FK, `temporada`, `precio_noche` decimal, `cama_supletoria` decimal | One row per apartment and season; `temporada` is `ALTA`, `MEDIA`, or `BAJA`; amounts are non-negative |

Seeded IDs and values are fixed by the supplied dataset. Catalog results use the
`property-catalog` source attribution. Room base rates, apartment nightly rates, and
Supplements are returned separately. When a configured season calendar maps every requested
night and the requested occupancy is valid, the application may calculate the combined
subtotal, VAT and final total using the stored supplement rules. Static
`habitacion.disponible` must not be reported as availability for a requested stay.

Migration V12 is the current catalog state: the Golpeceri apartment and Rosa room, together
with their dependent rates, configurations and reservation-channel policies, are retired and
must not be returned by catalog queries or guest-facing answers. V5-V11 remain historical
migrations and are not rewritten.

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

`SourceAttribution` records a source category (`WEB`, `PROPERTY_CATALOG`, `MISTER_PLAN`,
`BOOKING_OFFICIAL`, `BOOKING_APIFY`, or `FALLBACK`),
optional guest-safe label/reference, and internal outcome. `GuestReply` combines localized
text, source attributions, `grounded`, and `fallback` flags. Internal logs may record source,
outcome, duration, and correlation ID, but not message text, session ID, personal data, or
credentials.

## Relationships and Lifecycle

- `GuestMessage` values exist only while processing a request; a `ConversationSession` does
  not own or persist an append-only message history.
- A `GuestReply` may cite zero or more `SourceAttribution` values.
- A `CuratedKnowledgeDocument` belongs to one `Accommodation`.
- A Hotel `Accommodation` has a `hotel` subtype and contains many `habitacion` records;
  room prices are keyed by room and season. An Apartment `Accommodation` has an
  `apartamento` subtype with one seasonal-price row per season.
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
- Catalog questions use fixed parameterized reads. If no configured season calendar maps
  requested dates to a season, show stored rates by season without claiming which rate
  applies. When every requested night maps to a season and the required occupancy and
  supplement rules are defined, show the base rate, each supplement, subtotal without VAT,
  configured VAT, and final total with VAT; otherwise do not invent an amount.
- Only dynamically discovered read-only MCP availability capabilities or the read-only Apify
  adapter may be called. A failed, timed-out, empty, incompatible, or ambiguous source result
  cannot be translated into confirmed availability.
