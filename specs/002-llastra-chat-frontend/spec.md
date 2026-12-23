# Feature Specification: La Llastra Chat Frontend

**Feature Branch**: `002-llastra-chat-frontend`

**Created**: 2026-12-23

**Status**: Draft

**Input**: User description: "Create an independent feature for a minimal web frontend in
frontend/ that interacts with the existing La Llastra guest assistant backend."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Send a guest question (Priority: P1)

A guest opens the web frontend, chooses Spanish or English and optionally chooses Hotel
Rural or Apartamentos, then writes a question and sends it to the assistant. The
conversation view shows the guest message and the assistant response, including consulted
sources, whether the answer is grounded or a fallback, and the privacy notice returned by
the assistant.

**Why this priority**: Sending and receiving a useful answer is the minimum viable value of
the frontend.

**Independent Test**: Select a language and accommodation, send a representative question,
and verify that the conversation displays both messages and the complete safe response
metadata.

**Acceptance Scenarios**:

1. **Given** a usable conversation view, **When** the guest enters a non-blank question and
   sends it, **Then** the question appears as a guest message and the assistant response is
   added when the backend replies.
2. **Given** Spanish is selected, **When** the guest sends a question, **Then** the request
   uses Spanish and subsequent assistant content is displayed without changing earlier
   messages.
3. **Given** an accommodation is selected, **When** the guest sends a question, **Then** the
   request identifies that accommodation; when no accommodation is selected, the request
   leaves it unspecified.
4. **Given** the assistant returns sources, grounding/fallback status, and a privacy notice,
   **When** the response is displayed, **Then** those values are visible and understandable
   without exposing internal provider details, and only the selected language of a bilingual
   privacy notice is shown.

---

### User Story 2 - Continue or restart a conversation (Priority: P2)

A guest can refresh or revisit the frontend and continue using the same conversation
session. The guest can also choose "New conversation" to clear the visible history and
start with a new session.

**Why this priority**: Session continuity lets the backend retain relevant conversational
context while giving the guest control over when a conversation ends.

**Independent Test**: Send a message, reload the frontend, verify the same session is used,
then select "New conversation" and verify that the session and visible messages change.

**Acceptance Scenarios**:

1. **Given** no stored session exists, **When** the frontend starts, **Then** it creates and
   stores a new opaque session identifier before sending a message.
2. **Given** a stored session exists, **When** the frontend is reopened, **Then** it reuses
   that session for new messages.
3. **Given** an active conversation, **When** the guest selects "New conversation", **Then**
   the stored identifier is replaced, visible messages are cleared, and no previous message
   is sent again.
4. **Given** the guest changes language, **When** a new message is sent, **Then** only new
   content uses the selected language and earlier displayed messages remain unchanged.

---

### User Story 3 - Understand and recover from request states (Priority: P3)

A guest can see when a request is being processed and can recover from a failed request
without losing what they typed or accidentally sending duplicate messages.

**Why this priority**: Clear state and recovery behavior prevents confusion and protects the
guest from repeated or lost requests.

**Independent Test**: Simulate a delayed response and a standardized backend error, then
verify loading, error, preserved text, and manual retry behavior.

**Acceptance Scenarios**:

1. **Given** a message is being sent, **When** the backend has not replied, **Then** the
   frontend shows a visible localized loading state and prevents duplicate submission.
2. **Given** the backend returns a standardized error, **When** the frontend handles it,
   **Then** it shows a localized safe error without stack traces, internal messages, secrets,
   or sensitive values.
3. **Given** a request failed, **When** the error is displayed, **Then** the typed message is
   preserved and a manual "Retry" action is available.
4. **Given** a failed request, **When** the guest does not select "Retry", **Then** no
   automatic resend occurs and no failed message is persisted across reloads.
5. **Given** the guest submits an invalid or blank message, **When** validation runs, **Then**
   the frontend explains what is required and does not send a backend request.

### Edge Cases

- If the backend is unreachable, the frontend shows the same safe localized error behavior
  and does not expose network diagnostics.
- If a response contains no sources, the frontend still displays the answer and its grounded
  or fallback status without inventing attribution.
- If the response is marked as a fallback, the frontend labels it clearly and displays the
  returned privacy notice in the selected language.
- If the guest changes accommodation between messages, only the new selection is applied to
  later requests.
- If the guest selects "New conversation" while no request is active, the action still
  creates a clean session and empty view.
- If the guest selects "New conversation" while a request is active, the pending response
  must not repopulate the newly cleared conversation.
- If browser storage is unavailable or corrupted, the frontend creates a new session for the
  current use and does not expose storage details to the guest.
- The frontend must never contact Mister Plan, Booking, or any other external provider
  directly.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The frontend MUST provide a conversation view containing guest and assistant
  messages in chronological order.
- **FR-002**: The frontend MUST provide a text input and send action for non-blank messages.
- **FR-003**: The frontend MUST send each accepted message to the existing guest assistant
  backend using the active session, language, and optional accommodation selection.
- **FR-004**: The frontend MUST support Spanish and English language selection.
- **FR-005**: The selected language MUST apply only to newly submitted messages and MUST NOT
  translate or rewrite messages already displayed.
- **FR-006**: The frontend MUST support Hotel Rural, Apartamentos, and an unspecified
  accommodation selection.
- **FR-007**: The frontend MUST visibly indicate when a request is in flight and MUST prevent
  duplicate submissions while that request is active.
- **FR-008**: The frontend MUST display the assistant answer, consulted sources, grounded or
  fallback status, and the privacy notice returned by the backend, including its text,
  version, and link. When the returned notice contains both supported languages, only the
  segment matching the selected language MUST be displayed; the frontend MUST NOT translate
  or rewrite the notice.
- **FR-009**: The frontend MUST handle standardized backend errors and display localized,
  user-safe messages without stack traces, internal exception details, secrets, or sensitive
  values.
- **FR-010**: After a failed request, the frontend MUST preserve the typed message and offer
  an explicit manual "Retry" action.
- **FR-011**: The frontend MUST NOT retry failed requests automatically and MUST NOT submit a
  message more than once for a single send or retry action.
- **FR-012**: The frontend MUST create an opaque session identifier when none exists, persist
  it in local browser storage, and reuse it for later messages in the same conversation.
- **FR-013**: The frontend MUST provide a visible "New conversation" action that replaces the
  stored session identifier, clears visible messages, and prevents an old pending response
  from appearing in the new conversation.
- **FR-014**: The frontend MUST not persist failed message text or conversation messages
  beyond the active visible session.
- **FR-015**: The frontend MUST validate blank messages locally and MUST not send them to the
  backend.
- **FR-016**: The frontend MUST communicate only with the existing backend and MUST NOT make
  direct browser requests to booking, availability, AI, or other external providers.
- **FR-017**: The frontend MUST provide accessible labels and usable keyboard interaction for
  the message input, send action, language selector, accommodation selector, retry action,
  and new-conversation action.
- **FR-018**: Loading, error, grounded, fallback, and privacy-notice states MUST remain
  understandable when rendered in either supported language.

### Key Entities

- **Conversation Session**: An opaque identifier used to associate frontend messages with
  the backend conversation context; it can be replaced by starting a new conversation.
- **Displayed Message**: A guest or assistant message with its text, language at display
  time, and chronological position; displayed messages are not translated after creation.
- **Guest Preferences**: The current language and optional accommodation selection applied to
  newly submitted messages.
- **Assistant Response Metadata**: Sources, grounded/fallback status, and privacy notice
  accompanying an assistant answer.
- **Request State**: Idle, loading, successful, or failed state, including safe error text
  and retryable guest input when applicable.

## Out of Scope (First Release)

- Authentication, user accounts, or registration.
- Payments or payment gateways.
- Administration panels.
- Offline operation or native mobile applications.
- Explicit date, adult-count, or children's-age fields in the form; availability details are
  entered conversationally.
- Translating already displayed messages when the language changes.
- Automatic retries, offline queues, or persisting failed messages across reloads.
- Direct browser connections to Mister Plan, Booking, or any other external provider.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: In usability tests, at least 95% of guests can submit a non-blank question
  and identify the assistant response without assistance.
- **SC-002**: 100% of successful assistant responses display the answer, grounding/fallback
  status, and the privacy notice (selected-language text, version, link) returned by the
  backend.
- **SC-003**: 100% of simulated backend failures display a localized safe error, preserve
  the typed message, and expose a manual retry action without an automatic resend.
- **SC-004**: 100% of repeated-page-load tests reuse the stored session for the active
  conversation, while 100% of new-conversation tests use a replacement session and show no
  previous visible messages.
- **SC-005**: 100% of tests that change language preserve previously displayed messages and
  apply the new language only to later messages.
- **SC-006**: 100% of tests confirm that the browser communicates only with the guest
  assistant backend and never directly with external booking or AI providers.
- **SC-007**: At least 95% of keyboard-only test participants can reach and operate every
  primary control: send, language, accommodation, retry, and new conversation.
- **SC-008**: No accepted user action produces duplicate backend submissions in a suite of
  normal, loading, failure, retry, and new-conversation scenarios.

## Assumptions

- The existing backend contract remains available and already provides the response fields
  required by this feature.
- The frontend is initially used by guests without authentication or user accounts.
- Guests have a modern browser with local browser storage available in the normal case.
- Language and accommodation preferences reset on reload; only the session identifier
  persists.
- Availability details continue to be entered conversationally; the frontend does not add
  dedicated date, adult-count, or children's-age fields in this iteration.
- The frontend is evaluated as a single minimal web experience; administration, payments,
  offline operation, and native mobile applications are separate concerns.
- Deployment, framework selection, component structure, and build tooling will be defined in
  the implementation plan rather than this specification.