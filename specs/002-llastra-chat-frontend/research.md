# Research: La Llastra Chat Frontend

## Decision: Use the repository's mandated Angular frontend conventions

**Decision**: Implement the frontend with the current stable Angular release at
implementation time, standalone components, signals, and strict TypeScript.

**Rationale**: These conventions are explicit constitutional requirements. They also keep a
single-screen feature small: standalone components avoid a module hierarchy and signals
make request-state transitions explicit.

**Alternatives considered**: A separate UI framework or module-based Angular application was
rejected because it would conflict with the constitution and add migration cost without
feature value.

## Decision: Keep one typed backend boundary

**Decision**: Use one frontend client for `POST /api/v1/chat`, with typed request and
response mappings based on the canonical backend contract in
`specs/001-llastra-guest-assistant/contracts/chat-api.yaml`.

**Rationale**: The frontend has one backend dependency and no direct provider access. A
small manual mapping makes the allowed boundary visible and avoids introducing generated
client tooling for a single endpoint.

**Alternatives considered**: Calling provider endpoints from browser code was rejected for
security, CORS, and architectural reasons. A generated API client was rejected as
unnecessary for the current scope.

## Decision: Send language through the request locale

**Decision**: Send the selected Spanish or English locale as the `Accept-Language` request
header. Send the optional accommodation in the JSON body using `hotel-rural`,
`apartamentos`, or omission.

**Rationale**: The existing backend derives the response language from the request locale,
while its chat request schema does not define a language body field. This preserves the
existing contract and applies the selection only to new requests.

**Alternatives considered**: Adding a new backend body field was rejected because it would
duplicate the existing locale mechanism and expand the backend contract.

## Decision: Persist only the session identifier

**Decision**: Store one opaque session ID under a namespaced browser-storage key. Create it
with a cryptographically strong browser UUID generator when absent. If storage is unavailable
or invalid, use a new in-memory ID for the current page and show no storage diagnostics.

**Rationale**: The backend owns conversation retention; the frontend needs continuity but
must not persist message text or failed input. The fallback keeps the chat usable in
restricted browser contexts without weakening the privacy boundary.

**Alternatives considered**: Persisting the message transcript was rejected because the
feature explicitly limits browser persistence to the session ID. Cookies were rejected
because they would add server-coupled state for a value already sent in the request body.

## Decision: Invalidate stale responses by conversation generation

**Decision**: Associate every request with the current conversation generation. Starting a
new conversation increments the generation, clears visible state, and ignores any response
from an older generation. The active request is also cancelled when the client supports
cancellation.

**Rationale**: A late response must never repopulate a newly cleared conversation. Generation
checking is deterministic and remains safe even when cancellation races with a response.

**Alternatives considered**: Allowing the old response to complete was rejected because it
violates the new-conversation acceptance criteria. Persisting a request queue was rejected
as out of scope.

## Decision: Use a small localized UI dictionary

**Decision**: Keep only frontend chrome strings—labels, loading text, validation, error, retry,
and new-conversation text—in a small Spanish/English dictionary. Never translate backend
answer text. When the backend returns the configured bilingual privacy notice, display only
the segment matching the selected language without rewriting its policy content.

**Rationale**: The backend owns assistant language and policy wording. Selecting an existing
language segment keeps the authoritative notice intact without adding a translation service
or altering its meaning.

**Alternatives considered**: Client-side machine translation was rejected because it could
alter safety, privacy, or factual meaning.
