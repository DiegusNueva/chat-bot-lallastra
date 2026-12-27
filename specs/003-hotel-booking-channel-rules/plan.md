# Implementation Plan: Hotel Booking Channel Rules

**Branch**: `003-hotel-booking-channel-rules` | **Date**: 2026-12-23 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/003-hotel-booking-channel-rules/spec.md`

> **Historical plan:** Superseded by Flyway V12 for the active catalog. Rosa and Golpeceri
> remain only in historical migration/design context and are no longer runtime units.

## Summary

Persist the approved room configurations and reservation-channel policies as catalog data,
then expose them through the existing hexagonal catalog port. The assistant will use that
static evidence for room and channel questions, keep date-specific availability separate,
and return contact or optional Booking redirection guidance without calling disabled live
providers. The existing catalog schema remains unchanged; the feature is introduced through
a new Flyway migration after V8.

## Technical Context

**Language/Version**: Java 25

**Primary Dependencies**: Spring Boot 4.2.1, Spring AI 2.1.1, Spring JDBC, Flyway,
PostgreSQL, JUnit 5, AssertJ, Mockito

**Storage**: PostgreSQL catalog tables accessed with `JdbcTemplate`; ordered Flyway
migrations. No ORM or JSON blob is introduced.

**Testing**: Maven Wrapper, JUnit 5, AssertJ, Mockito, existing Spring integration tests,
PostgreSQL/Testcontainers validation where available

**Target Platform**: Spring Boot web service on Java 25, locally on Windows 11 and in the
existing container/Kubernetes deployment

**Project Type**: Single backend web service with REST, RAG, JDBC and optional external
availability adapters

**Performance Goals**: Preserve current chat latency and query count characteristics; the
catalog lookup must remain bounded to the small hotel/apartment catalog and must not add a
network call for static policy questions.

**Constraints**: Booking Demand API is unavailable; Booking and Mister Plan integrations
remain disabled in the target environment. Static eligibility is not availability. Rosa and
Golpeceri must never receive a reservation route. Secrets remain environment-provided.
Applied migrations V5-V8 must not be edited.

**Scale/Scope**: Seven hotel rooms, three apartments and the existing `/api/v1/chat`
contract. This feature adds a small normalized catalog extension, not a new service or
public endpoint.

## Constitution Check

All gates pass:

* Java 25, Spring Boot/Spring AI and Maven Wrapper are retained.
* Domain models and ports remain framework-free; JDBC, configuration and HTTP stay in
  infrastructure.
* Static answers remain grounded in the property catalog and live availability remains
  behind existing provider ports with timeout/fallback behavior.
* No secrets or provider credentials are added to source control.
* The design uses normalized JDBC tables and a new Flyway migration rather than an ORM,
  duplicate service or unbounded abstraction.
* Unit, integration and architectural tests will cover the new policy paths.

## Project Structure

### Documentation (this feature)

```text
specs/003-hotel-booking-channel-rules/
├── plan.md              # This file
├── research.md          # Phase 0 research decisions
├── data-model.md        # Phase 1 persistence and domain model
├── quickstart.md        # Phase 1 validation guide
├── contracts/
│   └── chat-behavior.md
└── tasks.md             # Created by /speckit-tasks
```

### Source Code (repository root)

```text
src/main/java/com/diegus/chatbotlallastra/
├── domain/model/
│   ├── CatalogRoom.java
│   ├── CatalogApartment.java
│   ├── BookingDestination.java
│   ├── BookingRedirectionRequest.java
│   ├── ReservationPolicyRequest.java
│   ├── ReservationPolicyResult.java
│   ├── ReservationPolicyOutcome.java
│   ├── RoomConfiguration.java
│   └── ReservationChannelPolicy.java
├── domain/port/out/
│   ├── PropertyCatalogPort.java
│   └── BookingRedirectionPort.java
├── application/usecase/
│   ├── AnswerKnowledgeQuestionUseCase.java
│   ├── ChatOrchestrationUseCase.java
│   └── ReservationPolicyUseCase.java
└── infrastructure/
    ├── configuration/
    │   ├── AssistantProperties.java
    │   └── BookingRedirectionConfiguration.java
    └── outbound/persistence/
        └── PropertyCatalogJdbcAdapter.java

src/main/resources/db/migration/
└── V9__seed_hotel_booking_channel_rules.sql

src/test/java/com/diegus/chatbotlallastra/
├── application/usecase/
├── infrastructure/outbound/persistence/
└── infrastructure/inbound/rest/
```

**Structure Decision**: Keep the existing single Spring Boot application and extend the
current property-catalog port. Room profiles and channel policies are domain records loaded
by the JDBC adapter. A small application use case handles reservation-policy guidance before
date-specific availability is attempted when the message names a known unit. Booking deep-link/widget access is exposed through an outbound port so application code does
not depend on Spring configuration or URLs. No new REST endpoint is needed.

### BookingRedirectionPort contract

* Input: `BookingRedirectionRequest` containing the resolved Booking-eligible room name and
  guest language. The configured deep-link URL, widget URL and host allow-list are
  dependencies of the infrastructure adapter, not user input.
* Output: `BookingDestination` containing `kind` (`DEEP_LINK`, `WIDGET` or `NONE`), an
  absolute `url` when the kind is not `NONE`, and a short reason code
  (`CONFIGURED`, `MISSING` or `INVALID_URL`).
* Priority: a valid deep link wins over a valid widget. If both are absent or invalid, the
  result is `NONE`.
* Validation: accept only absolute `https://` URLs whose host is in the externally
  configured allow-list. Reject `http://`, relative paths, `javascript:`, `data:` and
  hosts outside the allow-list.
* Side effects and errors: the port performs no network calls and does not mutate catalog
  state. Missing or invalid configuration returns `NONE` with a reason code and never throws
  to the caller.

### ReservationPolicyUseCase contract

* Method: `Optional<ReservationPolicyResult> evaluate(ReservationPolicyRequest request)`;
  return empty when the message is not a reservation or availability request.
* Input: `ReservationPolicyRequest` containing the already length-validated guest message,
  optional session ID, optional explicit accommodation and optional current conversation
  context (last accommodation, dates and guests).
* Room resolution: resolve only the approved names Azul, Verde, Amarilla, Roja, Rosa, Ducha,
  Hidro and Golpeceri plus explicitly approved aliases. If a named room belongs to a
  different accommodation, return `NEEDS_CLARIFICATION` before changing context. If no room
  is named and accommodation is absent, return accommodation-level guidance rather than
  guessing a room. Unknown or ambiguous names return one clarification outcome.
* Output: `ReservationPolicyResult` containing `outcome`
  (`BOOKING_ELIGIBLE`, `DIRECT_CONTACT`, `NOT_RESERVABLE`, `ACCOMMODATION_ONLY` or
  `NEEDS_CLARIFICATION`), the resolved room when applicable, a `BookingDestination` when
  applicable, and short reason codes. Direct-contact rendering remains with the existing
  contact service.
* Rules: Azul, Verde, Amarilla, Roja and Ducha are Booking-eligible; Hidro is direct-only;
  Rosa and Golpeceri are not reservable. The use case never claims date-specific availability.
* Side effects: none. Persistence and localized response rendering remain outside the use
  case.

## Design Decisions and Implementation Phases

### Phase 0: Research decisions

The decisions and rejected alternatives are recorded in [research.md](./research.md).
The key choice is normalized relational data: repeated room configurations cannot be
represented safely by the existing single `tipo` column, and a generic polymorphic policy
table would lose foreign-key integrity between rooms and apartments.

### Phase 1: Domain and persistence design

1. Add immutable domain records for room configurations and channel policies, including
   nullable bed dimensions when the source has not specified them.
2. Extend `CatalogRoom` and `CatalogApartment` without removing existing constructors used
   by current tests.
3. Add `V9__seed_hotel_booking_channel_rules.sql` with:
   `configuracion_habitacion`, `politica_canal_habitacion`, and
   `politica_canal_apartamento`. Seed only the approved facts:
   Azul, Verde, Amarilla, Roja and Ducha for Booking; Hidro for direct contact; Rosa and
   Golpeceri with no reservation channel; and Ducha's Mister Plan triple representation.
4. Extend `PropertyCatalogJdbcAdapter` with bounded joins and deterministic ordering.

### Phase 2: Application behavior

1. Include configurations and policies in catalog evidence with explicit wording that it is
   static accommodation information, never date-specific availability.
2. Ensure reservation/channel questions are treated as catalog questions even when live
   integrations are disabled.
3. Add a policy-guidance path for named units before availability lookup. It must reject
   Rosa and Golpeceri without a link or contact route, route Hidro to configured contacts,
   and describe Booking-eligible rooms without asserting a date is free.
4. Preserve Ducha's double-plus-extra-bed Mister Plan representation while reporting that
   Mister Plan is unavailable when its live integration is disabled.
5. Add Booking deep-link/widget configuration through an outbound port. When a valid
   destination is configured for a Booking-eligible room, the response MUST include it; if
   neither destination is valid, reuse the existing contact fallback. Never construct a URL
   from user input.

### Phase 3: Verification

1. Add domain and use-case tests for every named room/apartment and every channel outcome.
2. Add JDBC/integration coverage for V9 and for preservation of existing rates and static
   availability flags.
3. Add REST acceptance tests proving the response source is `property-catalog` for static
   facts, no response claims live availability with both providers disabled, and prohibited
   units receive no reservation path.
4. Run the quickstart scenarios, `mvnw.cmd test`, Flyway validation and the health check.

## Constitution Re-check After Design

The design continues to pass all constitutional gates. It adds no dependency, keeps the
domain free of Spring/JDBC/HTTP, preserves the existing REST contract, and makes the
provider-disabled behavior explicit in tests and fallback paths.

## Complexity Tracking

No constitutional violations. The feature reuses the existing application, JDBC adapter,
fallback service and REST contract; the only new persistence is the minimum normalized
schema needed to express multiple room modes and channel-specific policy safely.

