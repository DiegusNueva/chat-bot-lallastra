---

description: "Implementation tasks for hotel booking channel rules"
---

# Tasks: Hotel Booking Channel Rules

> **Historical task set:** Completed against the pre-V12 catalog. The current implementation
> must apply the forward-only V12 retirement migration and its updated runtime behavior.

**Input**: Design documents from `/specs/003-hotel-booking-channel-rules/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`,
`contracts/chat-behavior.md`, `quickstart.md`

**Tests**: Required by the feature specification and project constitution. Tests are listed
before implementation within each user-story phase.

## Phase 1: Setup

**Purpose**: Prepare feature-specific fixtures and configuration locations without changing
existing provider behavior.

- [X] T001 [P] Create shared hotel booking fixture constants for room names, room IDs and expected policy outcomes in `src/test/java/com/diegus/chatbotlallastra/support/HotelBookingChannelFixtures.java`
- [X] T002 [P] Add empty optional Booking deep-link, search-widget and host-allow-list property placeholders, without credentials or default URLs, in `src/main/resources/application.properties`, `src/main/resources/application-local.properties`, and `src/main/resources/application-prod.properties`
- [X] T003 [P] Add the feature's static behavior cases to `src/test/resources/evaluation/003-hotel-booking-channel-rules/corpus.json`, including Azul, Verde, Amarilla, Roja, Ducha, Hidro, Rosa and Golpeceri

---

## Phase 2: Foundational

**Purpose**: Add the shared domain, schema and adapter foundations required by all user
stories.

**Critical**: Complete this phase before implementing any user-story behavior.

- [X] T004 [P] Create `ReservationChannel` in `src/main/java/com/diegus/chatbotlallastra/domain/model/ReservationChannel.java` with exactly the values `BOOKING`, `MISTER_PLAN`, and `DIRECT`
- [X] T005 [P] Create `RoomConfiguration` in `src/main/java/com/diegus/chatbotlallastra/domain/model/RoomConfiguration.java` with `context`, `mode`, nullable `bedCount`, nullable `bedWidthCm`, positive `capacity`, and `extraBed`; reject blank context/mode, non-positive supplied counts/capacities, and negative supplied dimensions
- [X] T006 [P] Create `ReservationChannelPolicy` in `src/main/java/com/diegus/chatbotlallastra/domain/model/ReservationChannelPolicy.java` with a channel, eligibility and optional reason; keep it framework-free and immutable
- [X] T007 Extend `CatalogRoom` in `src/main/java/com/diegus/chatbotlallastra/domain/model/CatalogRoom.java` with immutable room configurations and channel policies while preserving existing constructors and seasonal-rate behavior
- [X] T008 Extend `CatalogApartment` in `src/main/java/com/diegus/chatbotlallastra/domain/model/CatalogApartment.java` with immutable channel policies while preserving existing constructors, rates and static catalog fields
- [X] T009 Add `BookingDestination` and `BookingRedirectionRequest` in `src/main/java/com/diegus/chatbotlallastra/domain/model/BookingDestination.java` and `src/main/java/com/diegus/chatbotlallastra/domain/model/BookingRedirectionRequest.java`, then define `BookingRedirectionPort.resolve(request)` in `src/main/java/com/diegus/chatbotlallastra/domain/port/out/BookingRedirectionPort.java` with `DEEP_LINK` before `WIDGET`, `NONE` reason codes, HTTPS-only allow-listed URLs, no network side effects and no thrown errors for invalid configuration
- [X] T010 Create `V9__seed_hotel_booking_channel_rules.sql` in `src/main/resources/db/migration/V9__seed_hotel_booking_channel_rules.sql` with foreign-keyed `configuracion_habitacion`, `politica_canal_habitacion`, and `politica_canal_apartamento` tables; preserve V5-V8 unchanged and enforce the documented enum/check constraints
- [X] T011 Seed V9 in `src/main/resources/db/migration/V9__seed_hotel_booking_channel_rules.sql` with only the approved facts: Azul double/150 cm plus individual, Verde double/two 90 cm beds plus individual, Amarilla and Roja double/150 cm, Ducha double/two 120 cm beds plus Mister Plan triple/extra-bed, Hidro direct-only, Rosa no-channel, and Golpeceri no-channel
- [X] T012 Extend `PropertyCatalogJdbcAdapter` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/PropertyCatalogJdbcAdapter.java` to load configurations and policies with deterministic ordering while preserving rates and static `disponible` flags
- [X] T013 Extend `AssistantProperties` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/AssistantProperties.java` and add the configured implementation in `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/BookingRedirectionConfiguration.java`; accept only absolute `https://` deep-link/widget URLs whose hosts are in `ASSISTANT_INTEGRATIONS_BOOKING_ALLOWED_HOSTS`, reject `http://`, relative, `javascript:`, `data:` and non-allow-listed URLs, and return `NONE` rather than throwing
- [X] T014 Add foundational domain and adapter tests in `src/test/java/com/diegus/chatbotlallastra/domain/model/RoomConfigurationTest.java` and `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/PropertyCatalogJdbcAdapterTest.java` for validation, ordering, foreign-keyed policy data and preservation of existing rates

**Checkpoint**: V9 and the enriched catalog can be loaded without provider calls; all existing
catalog tests still pass.

---

## Phase 3: User Story 1 - Understand room configurations (Priority: P1) 🎯 MVP

**Goal**: Answer approved bed and occupancy questions for named rooms without inventing
unspecified dimensions or modes.

**Independent Test**: Ask about Azul, Verde, Amarilla, Roja and Ducha and verify only the
approved configurations appear; ask about Rosa or Hidro and verify no unapproved bed detail
is added.

### Tests for User Story 1

- [X] T015 [P] [US1] Add unit cases for Azul, Verde, Amarilla, Roja, Ducha, Rosa and Hidro in `src/test/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCaseTest.java`, asserting `PROPERTY_CATALOG` attribution and no invented bed size
- [X] T016 [P] [US1] Add REST acceptance cases for the static room questions in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/HotelBookingChannelIntegrationTest.java`, asserting the existing response shape remains unchanged

### Implementation for User Story 1

- [X] T017 Update catalog evidence formatting in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCase.java` to render room modes, bed counts, bed widths, extra-bed context and the explicit distinction between static catalog information and date-specific availability
- [X] T018 Update catalog-question detection in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCase.java` and, if required by classifier behavior, `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiIntentClassificationAdapter.java` so bed/configuration/channel terms route to catalog evidence
- [X] T019 Add localized room-configuration wording and unsupported-configuration clarification in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCase.java`, stating only “individual” where the source does not specify a bed dimension
- [X] T020 Verify User Story 1 through the focused test command and update `specs/003-hotel-booking-channel-rules/quickstart.md` only if the runnable scenario or expected source semantics changed

**Checkpoint**: Static room questions are independently grounded and do not invoke Booking
or Mister Plan.

---

## Phase 4: User Story 2 - Explain reservation channels accurately (Priority: P1)

**Goal**: Enforce Booking eligibility, direct-contact routing and terminal no-channel outcomes
for named rooms and apartments.

**Independent Test**: Ask to reserve each named unit and verify that only Azul, Verde,
Amarilla, Roja and Ducha receive Booking guidance; Hidro receives direct-contact guidance;
Rosa and Golpeceri receive no reservation path.

### Tests for User Story 2

- [X] T021 [P] [US2] Add policy decision tests for Booking-eligible rooms, Hidro, Rosa and Golpeceri in `src/test/java/com/diegus/chatbotlallastra/application/usecase/ReservationPolicyUseCaseTest.java`
- [X] T022 [P] [US2] Add configured and unconfigured redirection tests in `src/test/java/com/diegus/chatbotlallastra/infrastructure/configuration/BookingRedirectionConfigurationTest.java`, ensuring user text cannot create a destination
- [X] T023 [P] [US2] Add REST acceptance cases for Booking, Hidro, Rosa and Golpeceri in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/HotelBookingChannelIntegrationTest.java`

### Implementation for User Story 2

- [X] T024 Implement `ReservationPolicyRequest`, `ReservationPolicyResult` and `ReservationPolicyOutcome` in `src/main/java/com/diegus/chatbotlallastra/domain/model/ReservationPolicyRequest.java`, `src/main/java/com/diegus/chatbotlallastra/domain/model/ReservationPolicyResult.java`, and `src/main/java/com/diegus/chatbotlallastra/domain/model/ReservationPolicyOutcome.java`, then implement `Optional<ReservationPolicyResult> evaluate(ReservationPolicyRequest request)` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ReservationPolicyUseCase.java`; return empty for non-reservation messages, otherwise use `BOOKING_ELIGIBLE`, `DIRECT_CONTACT`, `NOT_RESERVABLE`, `ACCOMMODATION_ONLY` or `NEEDS_CLARIFICATION`, resolve only approved room names/aliases, clarify conflicting or unknown accommodation, and never claim date availability
- [X] T025 Update `ChatOrchestrationUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ChatOrchestrationUseCase.java` to invoke the policy path for named reservation/availability requests without changing the public REST DTO
- [X] T026 Update `GuestAssistantConfiguration` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/GuestAssistantConfiguration.java` to wire the policy use case, catalog port, contact fallback and Booking redirection port by constructor
- [X] T027 Extend policy evidence and localized guidance in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCase.java` and `src/main/java/com/diegus/chatbotlallastra/application/usecase/ContactFallbackService.java` so Hidro uses configured direct contacts, Booking-eligible rooms use only approved destinations or fallback, and Rosa/Golpeceri receive neither links nor contacts
- [X] T028 Ensure `src/main/java/com/diegus/chatbotlallastra/application/usecase/ChatOrchestrationUseCase.java` does not append the existing Booking surcharge notice to Hidro, Rosa or Golpeceri responses

**Checkpoint**: Channel eligibility and reservation routes are enforced independently of
date-specific availability.

---

## Phase 5: User Story 3 - Handle unavailable live providers honestly (Priority: P1)

**Goal**: Keep Booking and Mister Plan disabled behavior explicit, preserve Ducha's future
triple representation and never claim date-specific availability without a trustworthy source.

**Independent Test**: Submit date-based requests with both live providers disabled and verify a
clear limitation, a valid fallback for eligible/direct routes, and no route for Rosa or
Golpeceri.

### Tests for User Story 3

- [X] T029 [P] [US3] Add disabled-provider tests in `src/test/java/com/diegus/chatbotlallastra/application/usecase/CheckAvailabilityUseCaseTest.java` asserting no confirmed availability and no provider call when Booking and Mister Plan are disabled
- [X] T030 [P] [US3] Add Ducha three-guest tests in `src/test/java/com/diegus/chatbotlallastra/application/usecase/ReservationPolicyUseCaseTest.java`, asserting “double plus one extra bed” is preserved without confirmation
- [X] T031 [P] [US3] Add provider interaction tests in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/mcp/AvailabilityAdaptersIntegrationTest.java`, asserting disabled configuration prevents outbound calls
- [X] T032 [P] [US3] Add date-based REST cases for eligible rooms, Hidro, Rosa and Golpeceri in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/HotelBookingChannelIntegrationTest.java`

### Implementation for User Story 3

- [X] T033 Update `ReservationPolicyUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ReservationPolicyUseCase.java` to preserve Ducha's `MISTER_PLAN` triple/extra-bed wording while delegating only trustworthy date checks
- [X] T034 Update `CheckAvailabilityUseCase` in `src/main/java/com/diegus/chatbotlallastra/application/usecase/CheckAvailabilityUseCase.java` and its fallback integration so disabled or failed providers produce an explicit limitation rather than a success-shaped result
- [X] T035 Verify `GuestAssistantConfiguration` in `src/main/java/com/diegus/chatbotlallastra/infrastructure/configuration/GuestAssistantConfiguration.java` keeps `BOOKING_MCP_ENABLED=false` and `MISTERPLAN_MCP_ENABLED=false` behavior isolated from static catalog reads
- [X] T036 Add source attribution and fallback assertions in `src/main/java/com/diegus/chatbotlallastra/domain/model/SourceType.java` consumers and `src/main/java/com/diegus/chatbotlallastra/application/usecase/LocalizedGuestReplyService.java` without changing existing source enum values
- [X] T037 [P] [US3] Add tests and handling for enabled providers that return `unsupported` or `ambiguous` availability results in `src/test/java/com/diegus/chatbotlallastra/application/usecase/CheckAvailabilityUseCaseTest.java` and `src/main/java/com/diegus/chatbotlallastra/application/usecase/CheckAvailabilityUseCase.java`; mark results unconfirmed and route to configured contact fallback without converting them into confirmed availability

**Checkpoint**: No date-specific response claims confirmed availability while the live
providers are disabled or untrustworthy.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Validate migration integrity, architecture, documentation and the complete
feature contract.

- [X] T038 [P] Add Flyway/PostgreSQL integration coverage for V9 in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/PropertyCatalogJdbcAdapterIntegrationTest.java`, asserting V5-V8 checksums and existing rates/static flags remain intact
- [X] T039 [P] Extend architecture checks in `src/test/java/com/diegus/chatbotlallastra/architecture/ArchitectureTest.java` so new domain records and ports remain free of Spring, JDBC, HTTP and infrastructure dependencies
- [X] T040 [P] Update `src/test/java/com/diegus/chatbotlallastra/integration/GuestAssistantAcceptanceTest.java` with the contract matrix from `specs/003-hotel-booking-channel-rules/contracts/chat-behavior.md`
- [X] T041 Run the complete `.\mvnw.cmd test` suite and record the verified scenarios in `specs/003-hotel-booking-channel-rules/quickstart.md`
- [X] T042 Run the local API health check and manual contract scenarios from `specs/003-hotel-booking-channel-rules/quickstart.md` without exposing credentials

---

## Dependencies & Execution Order

### Phase Dependencies

* **Setup (Phase 1)**: No code dependency; can start immediately.
* **Foundational (Phase 2)**: Depends on setup paths and blocks all user stories.
* **User Stories (Phases 3-5)**: Depend on the foundational domain, V9 schema, adapter and
  configuration tasks. They are all P1 but should be implemented in the order US1 → US2 →
  US3 because channel guidance consumes enriched catalog data and live fallback consumes
  channel guidance.
* **Polish (Phase 6)**: Depends on all selected user stories.

### User Story Dependencies

* **US1**: Depends only on Phase 2 and is the MVP.
* **US2**: Depends on Phase 2 and the enriched catalog from US1; its policy path is the
  enforcement point for named-unit reservation questions.
* **US3**: Depends on US2 so prohibited units are rejected before date availability and Ducha
  provider-specific wording is available.

### Parallel Opportunities

* T004-T006 can be implemented in parallel because they create separate framework-free
  domain files.
* T015-T016, T021-T023 and T029-T032 can be written in parallel because they target separate
  test files or independent test sections.
* T038-T040 can be implemented in parallel after the feature code stabilizes.
* Different user stories should not edit `AnswerKnowledgeQuestionUseCase.java` or
  `ChatOrchestrationUseCase.java` concurrently; those files are deliberate integration points.

## Parallel Example: User Story 1

```text
Task T015: Unit cases in src/test/java/.../AnswerKnowledgeQuestionUseCaseTest.java
Task T016: REST cases in src/test/java/.../HotelBookingChannelIntegrationTest.java
```

## Parallel Example: User Story 2

```text
Task T021: ReservationPolicyUseCaseTest.java
Task T022: BookingRedirectionConfigurationTest.java
Task T023: HotelBookingChannelIntegrationTest.java
```

## Parallel Example: User Story 3

```text
Task T029: CheckAvailabilityUseCaseTest.java
Task T030: Ducha policy tests
Task T031: Provider interaction tests
Task T032: Date-based REST cases
```

## Implementation Strategy

### MVP First (User Story 1 only)

1. Complete Setup and Foundational phases.
2. Complete US1 room configuration persistence, catalog loading and evidence.
3. Run the independent room-configuration tests and verify no provider calls.
4. Stop for validation before adding reservation routing.

### Incremental Delivery

1. Add US1 static room configurations.
2. Add US2 channel enforcement and approved direct/Booking guidance.
3. Add US3 disabled-provider and date-specific safeguards.
4. Run cross-cutting migration, architecture, acceptance and quickstart validation.

## Notes

* Every task uses the required `- [X]/[ ] T### [P?] [US?]` checklist format and names the
  implementation or test path.
* `P` marks only tasks that target separate files or independent test work.
* No task edits V5-V8; all schema changes belong in V9.
