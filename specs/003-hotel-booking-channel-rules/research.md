# Research: Hotel Booking Channel Rules

> **Historical research:** The pre-V12 negative policies for Rosa and Golpeceri are no longer
> active. Flyway V12 retires both units and removes their dependent catalog data.

## Decision 1: Normalize room configurations

**Decision**: Store approved room modes in a new `configuracion_habitacion` table and expose
them as immutable domain records.

**Rationale**: Azul and Verde have multiple occupancy modes, while Ducha has a normal
configuration and a Mister Plan-specific representation. The existing `habitacion.tipo`,
`permite_cama_supletoria` and seasonal-rate columns cannot represent those combinations
without overwriting existing catalog facts or encoding business rules in Java. A normalized
table keeps bed count, bed width, occupancy mode and extra-bed status queryable and testable.

**Alternatives considered**:

* Adding a second type or a comma-separated description to `habitacion` was rejected because
  it cannot represent repeated modes or provider-specific variants safely.
* A JSON column was rejected because the project deliberately uses simple PostgreSQL/JDBC
  catalog tables and the values need relational validation.
* Hard-coding the profiles in the prompt or Java was rejected because catalog data must be
  persisted, auditable and available to non-LLM tests.

## Decision 2: Use separate channel-policy tables for rooms and apartments

**Decision**: Use `politica_canal_habitacion` and `politica_canal_apartamento`, both keyed by
a real foreign key to their current catalog table. Supported channel values are
`BOOKING`, `MISTER_PLAN` and `DIRECT`.

**Rationale**: The schema models rooms and apartments as different child tables. Separate
policy tables preserve referential integrity and make it impossible to attach a policy to a
nonexistent unit. The policy explicitly distinguishes eligibility from live availability.
Rosa and Golpeceri can therefore be represented as explicit negative policies rather than
relying on an implicit default.

**Alternatives considered**:

* A polymorphic `(unit_type, unit_id)` table was rejected because PostgreSQL cannot enforce a
  foreign key to both child tables.
* A single policy column on `habitacion` or `apartamento` was rejected because one unit can
  have different outcomes per channel.
* Treating absence of a row as universally unavailable was rejected because it would hide the
  difference between an unreviewed property and an explicitly prohibited reservation path.

## Decision 3: Preserve static catalog data and add a new migration

**Decision**: Add V9 and never modify V5-V8.

**Rationale**: V5-V8 are already applied in existing environments. A new ordered migration
avoids checksum mismatches and preserves the catalog/rate/static-availability history.
V9 must be idempotent only through Flyway ordering; it must not use repair or mutate old
migration files.

**Alternatives considered**:

* Editing V6 or V8 was rejected because it recreates the checksum failure already fixed in
  this repository.
* A repeatable migration was rejected because the rules are versioned business data and need
  a one-time auditable change.

## Decision 4: Keep channel eligibility separate from live availability

**Decision**: Load channel policies for all catalog answers, but leave date-specific
availability behind the existing `CheckAvailabilityUseCase` and provider ports.

**Rationale**: A room being Booking-eligible does not mean a requested date is free. With
`BOOKING_MCP_ENABLED=false` and `MISTERPLAN_MCP_ENABLED=false`, no provider call or
simulated result is allowed. Static answers use `PROPERTY_CATALOG`; unavailable live
checks use the existing fallback semantics.

**Alternatives considered**:

* Inferring availability from `habitacion.disponible` was rejected because that flag is
  static catalog state, not a date-range inventory result.
* Returning a positive Booking result from a channel policy was rejected because it would
  violate the no-invention rule and FR-011/FR-012.

## Decision 5: Add optional Booking redirection, not Demand API access

**Decision**: Add configured deep-link/widget destinations behind an outbound
`BookingRedirectionPort`. The application MUST include a valid destination for
Booking-eligible units; otherwise it reuses `ContactFallbackService`.

**Rationale**: Booking has denied Demand API access for this publisher category. A configured
destination provides a concrete next step without pretending that the application can query
or confirm availability. Keeping URL resolution behind a port prevents the domain from
depending on Spring properties and prevents user text from becoming a URL.

**Alternatives considered**:

* Calling the Demand API was rejected because access is unavailable and would make the
  feature operationally dishonest.
* Scraping Booking or treating Apify as an authoritative Booking API was rejected because
  the user explicitly disabled both live services and the provider result is not guaranteed.
* Always returning a Booking link was rejected for Hidro, Rosa and Golpeceri.

## Decision 6: Add a policy-guidance path before date availability

**Decision**: Add a small application-level reservation policy use case used by chat
orchestration when a known room/apartment is named in a reservation or availability
question.

**Rationale**: Static channel restrictions must also apply to date-based messages. If every
such message went directly to `CheckAvailabilityUseCase`, Rosa or Golpeceri could receive
a generic availability fallback without the required prohibition, and Hidro could be
incorrectly treated as a Booking candidate. The policy path can refuse prohibited units,
route Hidro to contacts, and otherwise delegate date-specific checks without claiming
success.

**Alternatives considered**:

* Relying only on the LLM classifier was rejected because classification is probabilistic and
  cannot be the sole enforcement point for reservation restrictions.
* Adding room names to the public request DTO was rejected because the existing chat contract
  intentionally accepts natural-language messages and no new endpoint is needed.

## Resolved implementation unknowns

* No bed size will be invented for an individual Azul or Verde mode; nullable dimensions are
  permitted in the persisted profile and the response must say only “individual”.
* Rosa keeps its existing static catalog data but receives no invented bed profile.
* Golpeceri keeps its existing apartment/rate data but receives explicit no-channel policy.
* Existing contact configuration remains authoritative for phone, WhatsApp, email and generic
  fallback wording.
* Provider integrations remain disabled in the feature environment; the Mister Plan Ducha
  row documents a future representation, not a live booking capability.
