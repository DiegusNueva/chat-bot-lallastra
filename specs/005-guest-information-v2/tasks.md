---

description: "Implementation tasks for Guest Information v2"
---

# Tasks: Guest Information v2

**Input**: Design documents from `specs/005-guest-information-v2/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/chat-api-v2.yaml`, `quickstart.md`

**Tests**: Included because the specification requires automated acceptance scenarios, regression coverage, security checks and deployment validation.

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Confirm the existing project entry points and keep the implementation within the established stack.

- [X] T001 Confirm the existing Java 25, Maven Wrapper, Flyway, PostgreSQL and CI entry points in `pom.xml`, `.mvn/`, `src/main/resources/db/migration/` and `.github/workflows/ci-java.yml`; do not add a new persistence or search dependency.
- [X] T002 [P] Align the feature contract examples and validation expectations in `specs/005-guest-information-v2/contracts/chat-api-v2.yaml` and `specs/005-guest-information-v2/quickstart.md` with the existing `ChatDtos` request/response envelope in `src/main/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatDtos.java`.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Create the versioned catalog model and retrieval boundary required by all user stories.

**Checkpoint**: The database can persist and retrieve a published v2.0.0 catalog without changing pricing, availability or booking-policy tables.

- [X] T003 [P] Define immutable domain records/enums for `InformationVersion`, `AccommodationFact`, `NearbyRecommendation`, fact categories and accommodation scopes under `src/main/java/com/diegus/chatbotlallastra/domain/model/`; keep the domain free of Spring, JDBC and HTTP dependencies.
- [X] T004 Extend `src/main/java/com/diegus/chatbotlallastra/domain/port/out/PropertyCatalogPort.java` with a typed guest-information query that selects the current published version and accommodation scope; localized content is selected by the application layer.
- [X] T005 Create `src/main/resources/db/migration/V10__create_and_seed_guest_information_catalog.sql` with version, fact and recommendation tables, foreign keys and indexes; enforce the data-model constraints exactly: fact categories `POLICY`, `SCHEDULE`, `SERVICE`, `TRANSPORT`, `ATTRACTION`; fact scopes `HOTEL`, `APARTMENTS`, `BOTH`; required `title_es`, `title_en`, `content_es`, `content_en`; non-negative `sort_order`; recommendation kinds `RESTAURANT`, `BEACH`, `ATTRACTION`; optional non-negative `walking_minutes`; labels `HOTEL_RECOMMENDATION` and `SPECIAL_RECOMMENDATION`; and one published `2.0.0` information version.
- [X] T006 Seed every supplied v2.0.0 policy, schedule, service, transport and attraction fact plus every hotel/apartment restaurant and beach recommendation in `src/main/resources/db/migration/V10__create_and_seed_guest_information_catalog.sql`, preserving the exact values `4`, `< 7 kg`, `15:00`, `17:00`, `12:00`, `20:00` and the supplied recommendation associations.
- [X] T007 Implement JDBC row mapping and current-version retrieval in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/PropertyCatalogJdbcAdapter.java`; return only facts/recommendations for the requested accommodation and never mix hotel and apartment scopes.
- [X] T008 [P] Add migration and adapter coverage in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/PropertyCatalogAdapterTest.java` for version selection, required localized content, scope filtering, recommendation metadata and persistence after application restart.

---

## Phase 3: User Story 1 - Consult policies and stay conditions (Priority: P1) 🎯 MVP

**Goal**: Answer minimum-stay, pet, reservation-amount and cancellation questions with exact accommodation-specific constraints and safe clarification when the accommodation is missing.

**Independent Test**: Ask each policy question for the hotel and apartments in Spanish and English; verify `grounded=true`, `source=property-catalog`, exact constraints and no invented condition.

### Tests for User Story 1

- [X] T009 [P] [US1] Add classifier tests in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiIntentClassificationAdapterTest.java` for minimum-stay, pet, cancellation and reservation-amount wording, including ambiguous pet questions that require accommodation clarification.
- [X] T010 [P] [US1] Add application tests in `src/test/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCaseTest.java` for four-night high-season minimum stay, hotel no-pets, apartment one-pet-under-seven-kilograms, free cancellation, no minimum reservation amount, bilingual responses and `property-catalog` attribution.
- [X] T011 [US1] Add regression assertions in `src/test/java/com/diegus/chatbotlallastra/application/usecase/PriceCalculationUseCaseTest.java` and `src/test/java/com/diegus/chatbotlallastra/application/usecase/ReservationPolicyUseCaseTest.java` proving the new policy retrieval does not change existing price or booking-policy behavior.

### Implementation for User Story 1

- [X] T012 [US1] Extend deterministic intent extraction in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiIntentClassificationAdapter.java` to recognize policy topics and preserve hotel/apartment scope, while returning clarification for accommodation-dependent questions without scope.
- [X] T013 [US1] Implement policy evidence selection and exact constraint formatting in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCase.java`; use only retrieved catalog facts, preserve requested language and return the existing safe fallback when no fact is confirmed.
- [X] T014 [US1] Integrate policy retrieval through `src/main/java/com/diegus/chatbotlallastra/application/usecase/ChatOrchestrationUseCase.java` and `src/main/java/com/diegus/chatbotlallastra/application/usecase/ConversationContextService.java` without exposing persistence records through `src/main/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatController.java`.

**Checkpoint**: User Story 1 is independently functional and all existing pricing/booking tests remain green.

---

## Phase 4: User Story 2 - Consult services, schedules and arrival (Priority: P1)

**Goal**: Answer breakfast, check-in/check-out, late-arrival, key pickup, internet and parking questions for the correct accommodation.

**Independent Test**: Ask each service and schedule question for the hotel and apartments in both supported languages; verify exact times, inclusions and late-arrival qualification.

### Tests for User Story 2

- [X] T015 [P] [US2] Add classifier tests in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiIntentClassificationAdapterTest.java` for breakfast, check-in, check-out, late arrival, coded key box, fiber-optic internet and free parking wording.
- [X] T016 [P] [US2] Add application tests in `src/test/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCaseTest.java` for hotel `15:00/12:00`, apartment `17:00/12:00`, homemade non-buffet breakfast, no apartment breakfast, after-20:00 contact instruction and shared services in Spanish and English.
- [X] T017 [US2] Add REST/contract assertions in `src/test/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatControllerIntegrationTest.java` and `src/test/java/com/diegus/chatbotlallastra/contract/ChatApiContractTest.java` for successful grounded service answers and a safe response for an unsupported late-arrival guarantee.

### Implementation for User Story 2

- [X] T018 [US2] Extend `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiIntentClassificationAdapter.java` with deterministic service and schedule topics without weakening the existing date, price or availability classification.
- [X] T019 [US2] Add localized service/schedule evidence rendering in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCase.java`, explicitly stating that hotel arrival after 20:00 requires contacting the establishment and is not guaranteed.
- [X] T020 [US2] Verify request-language propagation and source attribution in `src/main/java/com/diegus/chatbotlallastra/application/usecase/ChatOrchestrationUseCase.java` and `src/main/java/com/diegus/chatbotlallastra/infrastructure/inbound/rest/ChatDtos.java` for the new catalog answers.

**Checkpoint**: User Stories 1 and 2 both work independently, including exact times and operational restrictions.

---

## Phase 5: User Story 3 - Consult surroundings and recommendations (Priority: P2)

**Goal**: Return accommodation-specific transport, restaurant, beach and attraction recommendations without mixing locations.

**Independent Test**: Ask for hotel and apartment surroundings in Spanish and English and verify every named recommendation, label, walking-time approximation and location context.

### Tests for User Story 3

- [X] T021 [P] [US3] Add recommendation retrieval assertions in `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/PropertyCatalogAdapterTest.java` and `src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/PropertyCatalogJdbcAdapterIntegrationTest.java` for all hotel restaurants, all apartment restaurants, hotel Cuevas del Mar, apartment Guadamía/Cuevas del Mar and Los Bufones de Pría at Garaña de Pría.
- [X] T022 [P] [US3] Add recommendation answer tests in `src/test/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCaseTest.java` for hotel transport, the hotel eight-minute restaurant context, Tienda Micro-Llagar El Cuchareru as hotel recommendation, Restaurante La Puente as special apartment recommendation and bilingual output.
- [X] T023 [US3] Add cross-scope regression tests in `src/test/java/com/diegus/chatbotlallastra/application/usecase/ChatOrchestrationUseCaseTest.java` proving an apartment question cannot return hotel-only recommendations and vice versa.

### Implementation for User Story 3

- [X] T024 [US3] Extend topic and place extraction in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/llm/SpringAiIntentClassificationAdapter.java` for restaurants, beaches, transport, Los Bufones de Pría and accommodation-specific context.
- [X] T025 [US3] Implement recommendation query grouping and localized formatting in `src/main/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCase.java`, preserving `walking_minutes`, `recommendation_label` and `location_context` only when stored.
- [X] T026 [US3] Complete recommendation SQL mapping and ordering in `src/main/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/PropertyCatalogJdbcAdapter.java`, keeping restaurant, beach and attraction associations scoped to the lodging.

**Checkpoint**: All supplied surroundings and recommendations are grounded, localized and correctly associated.

---

## Phase 6: User Story 4 - Publish the assistant version (Priority: P3)

**Goal**: Identify, validate and promote the completed capability as product version `v2.0.0` without breaking existing catalog behavior.

**Independent Test**: Run all automated gates, validate representative deployed requests, verify release metadata and promote only the validated commit to `main` with tag `v2.0.0`.

### Tests for User Story 4

- [X] T027 [P] [US4] Add release metadata assertions in `src/test/java/com/diegus/chatbotlallastra/contract/ChatApiContractTest.java` or the existing version test to verify the service/OpenAPI contract identifies `2.0.0` while the route remains `/api/v1/chat`.
- [X] T028 [P] [US4] Add a regression scenario in `src/test/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCaseTest.java` for an absent or unsupported fact, verifying an explicit safe fallback with no fabricated policy or recommendation.

### Implementation and release for User Story 4

- [X] T029 [P] [US4] Set the backend product version to `2.0.0` in `pom.xml`, update the generated/public API metadata in `openapi.json`, and align the frontend package version in `frontend/package.json` without changing the `/api/v1/chat` route.
- [X] T030 [P] [US4] Update release and usage documentation in `README.md` and `specs/005-guest-information-v2/quickstart.md` with the v2.0.0 catalog capability, validation commands and no-guarantee late-arrival wording.
- [ ] T031 [US4] Run `.\mvnw.cmd test`, the checks represented by `.github/workflows/ci-java.yml`, and the deployment validation represented by `.github/workflows/deploy-development.yml`; fix only feature-related failures and record the validated commit for promotion.
- [ ] T032 [US4] After all tests, SAST, SCA, container scans and `develop` smoke tests pass, promote the validated commit to `main`, create the `v2.0.0` Git tag/release, and verify the published service with the scenarios in `specs/005-guest-information-v2/quickstart.md`.

**Checkpoint**: The release is identifiable as v2.0.0 and existing prices, availability, booking policies and grounded answers still work.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Final quality, architecture and persistence checks across all stories.

- [X] T033 [P] Run ArchUnit and inspect `src/test/java/com/diegus/chatbotlallastra/architecture/` to confirm domain purity, port direction and thin REST adapters after the new catalog types are added.
- [X] T034 [P] Run `git diff --check` and review the migration/code diff for secrets, credentials, unrelated price/availability changes and accidental changes to applied migrations.
- [ ] T035 Execute every validation scenario in `specs/005-guest-information-v2/quickstart.md`, including restart persistence, Spanish/English answers, ambiguous-scope clarification and no-fabrication fallback.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No code dependency; confirms existing entry points.
- **Foundational (Phase 2)**: Depends on Setup and blocks all user stories.
- **User Stories 1-3 (Phases 3-5)**: Depend on Foundational. They are logically independent after the shared catalog/retrieval boundary is complete, although implementation should avoid simultaneous edits to the same Java files.
- **User Story 4 (Phase 6)**: Depends on Stories 1-3 and all automated tests.
- **Polish (Phase 7)**: Depends on the desired release scope and precedes final promotion.

### User Story Dependencies

- **US1 (P1)**: Can start after Phase 2; MVP policy slice.
- **US2 (P1)**: Can start after Phase 2; shares the generic evidence path but is independently testable.
- **US3 (P2)**: Can start after Phase 2; uses the same catalog version and is independently testable.
- **US4 (P3)**: Depends on US1, US2 and US3 for release validation.

### Parallel Opportunities

- T003, T004 and T008 can be prepared in parallel when their shared interfaces are coordinated.
- T009-T011 can run in parallel because they target separate test concerns.
- T015-T017 can run in parallel because they target separate test/contract concerns.
- T021-T023 can run in parallel because they target retrieval, answer and cross-scope behavior separately.
- T029-T030 and T033-T034 can run in parallel after implementation stabilizes.
- US1, US2 and US3 can be split across contributors after Phase 2, but shared files must be merged sequentially.

## Parallel Example: User Story 1

```text
Task: T009 classifier tests in src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/ai/SpringAiIntentClassificationAdapterTest.java
Task: T010 policy answer tests in src/test/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCaseTest.java
Task: T011 price/booking regression tests in src/test/java/com/diegus/chatbotlallastra/application/usecase/
```

## Parallel Example: User Story 2

```text
Task: T015 service classifier tests in src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/ai/SpringAiIntentClassificationAdapterTest.java
Task: T016 service answer tests in src/test/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCaseTest.java
Task: T017 REST contract assertions in src/test/java/com/diegus/chatbotlallastra/contract/ChatApiContractTest.java
```

## Parallel Example: User Story 3

```text
Task: T021 recommendation adapter tests in src/test/java/com/diegus/chatbotlallastra/infrastructure/outbound/persistence/PropertyCatalogAdapterTest.java
Task: T022 recommendation answer tests in src/test/java/com/diegus/chatbotlallastra/application/usecase/AnswerKnowledgeQuestionUseCaseTest.java
Task: T023 cross-scope orchestration tests in src/test/java/com/diegus/chatbotlallastra/application/usecase/ChatOrchestrationUseCaseTest.java
```

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1 and Phase 2.
2. Implement and validate policy questions in Phase 3.
3. Stop at the Phase 3 checkpoint and verify exact constraints, language, source attribution and no-fabrication behavior.

### Incremental Delivery

1. Add User Story 1 for policy decisions.
2. Add User Story 2 for operational stay planning.
3. Add User Story 3 for local surroundings.
4. Complete User Story 4 only after CI, security checks and deployment validation pass.
5. Promote the validated release to `main` and tag `v2.0.0`.

## Completion Criteria

- Every task uses the required `- [ ] [TaskID] [P?] [Story?]` checklist format.
- Every implementation task names one or more concrete repository paths.
- Each user story has an independent test criterion and acceptance-focused tests.
- Existing price, availability and booking-policy behavior remains covered by regression tests.
