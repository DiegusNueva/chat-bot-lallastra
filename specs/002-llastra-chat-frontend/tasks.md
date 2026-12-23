---

description: "Task list for the La Llastra Chat Frontend"

---

# Tasks: La Llastra Chat Frontend

**Input**: Design documents from `specs/002-llastra-chat-frontend/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`,
`contracts/chat-backend.md`, and `.specify/memory/constitution.md`.

**Tests**: Focused unit, component, contract-boundary, accessibility, and browser-state tests
are included because the feature has measurable request, privacy, session, and no-duplicate
acceptance criteria.

**Organization**: Tasks are grouped by the three prioritized user stories in `spec.md`.

## Phase 1: Setup

**Purpose**: Create the standalone frontend workspace and reproducible development commands.

- [X] T001 [P] Create the `frontend/` application workspace with `package.json`, `package-lock.json`, `angular.json`, `tsconfig.json`, `tsconfig.app.json`, and `tsconfig.spec.json` using the current stable Angular release, standalone components, signals, and strict TypeScript.
- [X] T002 [P] Add `frontend/.gitignore` and repository ignore coverage for `frontend/node_modules/`, `frontend/dist/`, test output, local environment files, and browser-debug artifacts without ignoring source files.
- [X] T003 [P] Add `frontend/src/styles.css` and the base document shell in `frontend/src/index.html` with responsive layout defaults, readable focus styles, and no provider URLs or secrets.
- [X] T004 Configure `frontend/package.json` scripts for start, build, test, and lint/type-check commands and document supported Node/npm versions in `frontend/README.md`; this task depends on T001 because it modifies the generated package manifest.

---

## Phase 2: Foundational

**Purpose**: Establish shared types, the backend boundary, safe UI text, and request lifecycle
before user-story implementation.

**⚠️ CRITICAL**: No user story implementation starts until this phase is complete.

- [X] T005 [P] Define strict frontend domain types in `frontend/src/app/chat/chat.models.ts` for `ConversationSession`, `GuestPreferences`, `DisplayedMessage`, `RequestState`, `BackendError`, source attribution, and privacy notice fields from `contracts/chat-backend.md`.
- [X] T006 [P] Implement the Spanish/English UI dictionary in `frontend/src/app/shared/ui-text.ts`, covering labels, loading, blank-message validation, safe errors, retry, and new-conversation text; initialize the selected language to Spanish without translating backend answers or privacy notices.
- [X] T007 [P] Implement safe problem-response mapping in `frontend/src/app/shared/safe-error.ts`; map RFC 7807 and network/malformed responses to localized user-safe messages and never expose raw `detail`, stack traces, exception names, secrets, URLs, or unknown fields.
- [X] T008 [P] Implement the typed backend client in `frontend/src/app/chat/chat-api.client.ts` for `POST /api/v1/chat`, sending `Accept-Language: es|en`, `Content-Type: application/json`, the opaque `sessionId`, the non-blank message up to 4,000 characters, and optional `hotel-rural|apartamentos` accommodation while omitting unspecified accommodation.
- [X] T009 [P] Implement browser session storage handling in `frontend/src/app/chat/chat-session.store.ts` using the canonical key `llastra_chat_session_id`; create a UUID-shaped opaque ID when absent, persist only that ID, recover from unavailable/corrupted storage with an in-memory ID, and expose no storage diagnostics to guests.
- [X] T010 Add `frontend/src/app/chat/chat-state.service.ts` to own signals for messages, preferences, request state, retryable input, session generation, and one-active-request coordination; define the state transitions `idle -> loading -> success|failure`, `failure -> loading` only by manual retry, and `loading -> idle` on new conversation.
- [X] T011 Add `frontend/src/main.ts` and `frontend/src/app/app.config.ts` to bootstrap the standalone application, provide HttpClient, and keep all outbound communication behind `chat-api.client.ts`.
- [X] T012 Add foundational tests in `frontend/src/app/chat/chat-api.client.spec.ts`, `frontend/src/app/chat/chat-session.store.spec.ts`, and `frontend/src/app/shared/safe-error.spec.ts` for request headers/body mapping, storage fallback, RFC 7807 redaction, and no direct-provider boundary.

**Checkpoint**: Shared types, safe error handling, session storage, backend mapping, and
request lifecycle are ready for story implementation.

---

## Phase 3: User Story 1 - Send a Guest Question (Priority: P1) 🎯 MVP

**Goal**: Provide a usable conversation view that sends one question and displays the full
safe assistant response.

**Independent Test**: Select language and accommodation, send a non-blank question, and
confirm chronological guest/assistant messages plus sources, grounded/fallback status, and
privacy notice.

### Tests for User Story 1

- [X] T013 [P] [US1] Add component tests in `frontend/src/app/app.component.spec.ts` for guest-message entry, chronological message display, language selection, accommodation selection, successful response metadata, and localized UI labels.
- [X] T014 [US1] Add response-display tests in `frontend/src/app/app.component.spec.ts` for zero sources, guest-safe source references, grounded answers, fallback answers, and privacy notice text/version/link.

### Implementation for User Story 1

- [X] T015 [P] [US1] Define the conversation view component structure in `frontend/src/app/app.component.ts` and `frontend/src/app/app.component.html` with message list, message input, send action, language selector, accommodation selector, and response metadata regions.
- [X] T016 [US1] Bind `frontend/src/app/app.component.ts` to `chat-state.service.ts` so a non-blank message is appended as a guest message, sent once with current preferences, and followed by one assistant message on success.
- [X] T017 [US1] Render assistant metadata in `frontend/src/app/app.component.html` and `frontend/src/app/app.component.css`: answer, each guest-safe source label/reference, grounded/fallback indicator, confirmation-required indicator when supplied, and privacy notice text/version/link.
- [X] T018 [US1] Add responsive conversation styling in `frontend/src/app/app.component.css` and `frontend/src/styles.css` so guest and assistant messages remain distinguishable and readable on narrow and wide screens without requiring a second page.
- [X] T019 [US1] Add accessible labels, focus order, keyboard submission, and live-region semantics in `frontend/src/app/app.component.html` for the message input, send action, language selector, accommodation selector, and assistant status updates.

**Checkpoint**: User Story 1 is independently usable as the MVP and does not require
session restart or failure recovery beyond the shared foundation.

---

## Phase 4: User Story 2 - Continue or Restart a Conversation (Priority: P2)

**Goal**: Reuse the active opaque session across reloads while providing a visible clean
conversation reset.

**Independent Test**: Send a message, reload, send another message with the same session,
then select “New conversation” and confirm a replacement session and empty visible history.

### Tests for User Story 2

- [X] T020 [US2] Add session lifecycle tests in `frontend/src/app/chat/chat-state.service.spec.ts` for first-use session creation, reload reuse, storage fallback, and persistence of only the session identifier.
- [X] T021 [P] [US2] Add new-conversation tests in `frontend/src/app/app.component.spec.ts` for replacement session creation, visible message clearing, failed-input clearing, and unchanged preferences.
- [X] T022 [US2] Add stale-response tests in `frontend/src/app/chat/chat-state.service.spec.ts` for a delayed response that arrives after “New conversation” and must not repopulate the new conversation.

### Implementation for User Story 2

- [X] T023 [US2] Implement session initialization and reuse in `frontend/src/app/chat/chat-state.service.ts` using the storage key and `ConversationSession` rules from `data-model.md`; do not restore message text after reload.
- [X] T024 [US2] Implement the “New conversation” action in `frontend/src/app/chat/chat-state.service.ts` and expose it through `frontend/src/app/app.component.ts`; increment generation, cancel or ignore the old request, replace the stored session ID, and clear visible messages and retryable input.
- [X] T025 [US2] Add the visible “New conversation” control and localized accessible label in `frontend/src/app/app.component.html`, `frontend/src/app/app.component.css`, and `frontend/src/app/shared/ui-text.ts`.
- [X] T026 [US2] Ensure language and accommodation changes in `frontend/src/app/chat/chat-state.service.ts` affect only later requests while preserving each displayed message’s original language and content.

**Checkpoint**: User Stories 1 and 2 work independently; reload continuity and explicit
conversation reset cannot leak old visible or pending state.

---

## Phase 5: User Story 3 - Understand and Recover from Request States (Priority: P3)

**Goal**: Make loading, safe errors, manual retry, and duplicate prevention explicit and
localized.

**Independent Test**: Simulate delayed success, RFC 7807 failure, network failure, and retry;
confirm safe messages, preserved input, no automatic resend, and no duplicate request.

### Tests for User Story 3

- [X] T027 [P] [US3] Add request-state tests in `frontend/src/app/chat/chat-state.service.spec.ts` for immediate loading state, one active request, success transition, and duplicate-send prevention.
- [X] T028 [US3] Add failure/retry tests in `frontend/src/app/chat/chat-state.service.spec.ts` for RFC 7807 errors, network errors, preserved typed text, explicit retry, no automatic retry, and exactly one request per retry action.
- [X] T029 [P] [US3] Add accessibility tests in `frontend/src/app/app.component.spec.ts` for localized loading/error announcements, retry control labeling, keyboard operation, and safe rendering of error content.

### Implementation for User Story 3

- [X] T030 [US3] Add loading and failure rendering to `frontend/src/app/app.component.html` and `frontend/src/app/app.component.css`, including localized status text, disabled duplicate-send state, safe error text, preserved input, and manual “Retry” action.
- [X] T031 [US3] Implement explicit retry in `frontend/src/app/chat/chat-state.service.ts` using the preserved message and current session/preferences, with no automatic resend and no duplicate assistant history.
- [X] T032 [US3] Enforce local validation in `frontend/src/app/chat/chat-state.service.ts` and `frontend/src/app/app.component.ts` for blank input and the backend contract’s 4,000-character maximum before any request is issued.
- [X] T033 [US3] Add safe handling for malformed responses and unknown source fields in `frontend/src/app/chat/chat-api.client.ts` and `frontend/src/app/shared/safe-error.ts`; display no internal diagnostics.
- [X] T034 [US3] Add browser-boundary and privacy tests in `frontend/src/app/chat/chat-api.client.spec.ts` and `frontend/src/app/app.component.spec.ts` proving only the configured backend is contacted and no secrets, stack traces, or sensitive values are shown.

**Checkpoint**: All three user stories are independently testable with deterministic
success, failure, retry, accessibility, and privacy scenarios.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Package, document, validate, and keep the frontend maintainable.

- [X] T035 [P] Add `frontend/README.md` with local setup, backend-origin configuration, supported commands, storage/privacy boundaries, and the provider non-contact rule from `contracts/chat-backend.md`.
- [X] T036 [P] Add or update root `.gitignore` and `frontend/.gitignore` to exclude generated frontend output, dependencies, local environment files, and test artifacts while retaining lockfiles and source.
- [X] T037 [P] Add `frontend/src/app/app.component.css` and `frontend/src/styles.css` refinements for responsive layout, visible keyboard focus, readable status contrast, and reduced-motion-friendly loading behavior.
- [X] T038 Run `npm test` from `frontend/` and fix only relevant frontend test failures, preserving the requirement that no accepted action creates duplicate backend submissions.
- [X] T039 Run `npm run build` from `frontend/` and fix only relevant type-check, bundle, or configuration failures.
- [X] T040 Add `frontend/proxy.conf.json` and configure `angular.json` `serve.options.proxyConfig` so local `/api` requests reach the running backend without frontend CORS changes; then run every validation scenario in `specs/002-llastra-chat-frontend/quickstart.md` with a deterministic backend stub and record any requirement-driven correction in the feature artifacts.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependency; creates the frontend workspace.
- **Foundational (Phase 2)**: Depends on Setup and blocks all user stories.
- **User Story 1 (Phase 3)**: Depends on Foundation and is the MVP.
- **User Story 2 (Phase 4)**: Depends on Foundation and integrates with the US1 state boundary.
- **User Story 3 (Phase 5)**: Depends on Foundation and integrates with the US1/US2 request lifecycle.
- **Polish (Phase 6)**: Depends on the stories selected for release.

### User Story Dependencies

- **US1 (P1)**: Can start after Phase 2; no dependency on later stories.
- **US2 (P2)**: Requires the shared state and message boundary from Phase 2; extends US1 presentation.
- **US3 (P3)**: Requires the shared client/state boundary and extends US1/US2 controls.

### Within Each User Story

- Tests are written before implementation and must fail for the missing behavior.
- Shared models and clients precede state services.
- State services precede component bindings and styling.
- A story checkpoint is validated before the next story begins.

## Parallel Opportunities

- **Setup**: T001, T002, and T003 can run in parallel; T004 follows T001 because it modifies the generated package manifest.
- **Foundation**: T005, T006, T007, T008, and T009 can run in parallel; T010–T012 follow their contracts.
- **US1**: T013 and T015 can run in parallel because tests and component structure are separate files; T014 follows T013 and T017 follows T015.
- **US2**: T021 and T023 can run in parallel after the shared state boundary exists; T020 and T022 remain sequential because they share the state-service test file.
- **US3**: T027 and T029 can run in parallel because they use separate test files; T028 follows T027 because both update the state-service test file.
- **Polish**: T035, T036, and T037 can run in parallel before T038–T040.

## Parallel Example: User Story 1

```text
Task T013: Component requirements tests in frontend/src/app/app.component.spec.ts
Task T015: Conversation view structure in frontend/src/app/app.component.ts and .html
```

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Setup and Foundation.
2. Complete US1 tests and implementation.
3. Run the independent US1 test and quickstart scenarios.
4. Stop for a usable chat demo before adding session reset and recovery polish.

### Incremental Delivery

1. Deliver the chat view and backend response metadata (US1).
2. Add session reuse and “New conversation” (US2).
3. Add loading, safe errors, manual retry, accessibility, and privacy boundary validation (US3).
4. Run final build and quickstart validation.
