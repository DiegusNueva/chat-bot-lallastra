# Data Model: La Llastra Chat Frontend

## ConversationSession

Represents the active opaque identifier used for backend conversation context.

| Field | Type | Rules |
|-------|------|-------|
| `id` | string | UUID-shaped opaque value; generated when no valid stored value exists |
| `generation` | number | Starts at zero and increases whenever a new conversation begins |
| `persisted` | boolean | Indicates whether the ID was successfully stored; never shown as a diagnostic |

The session ID is the only frontend-persisted value. The backend remains responsible for
session retention and expiration.

The canonical browser-storage key is `llastra_chat_session_id`. Language and accommodation
preferences are not persisted and reset to their defaults when the page is reloaded.

## GuestPreferences

Current selections applied only to newly submitted messages.

| Field | Type | Rules |
|-------|------|-------|
| `language` | `es` \| `en` | Defaults to Spanish for the initial view |
| `accommodation` | `hotel-rural` \| `apartamentos` \| absent | Absent means no property selected |

Changing preferences does not rewrite existing displayed messages.

## DisplayedMessage

Immutable item in the visible chronological conversation.

| Field | Type | Rules |
|-------|------|-------|
| `id` | string | Frontend-unique identifier |
| `role` | `guest` \| `assistant` \| `error` | Identifies how the item is presented |
| `text` | string | Non-blank display text |
| `language` | `es` \| `en` | Language selected when the item was created |
| `sources` | list of source attribution | Assistant messages may contain zero or more guest-safe sources |
| `grounded` | boolean \| absent | Present for assistant responses |
| `fallback` | boolean \| absent | Present for assistant responses |
| `privacyNotice` | privacy notice \| absent | Present when returned by the backend |

Assistant source references must remain guest-safe URLs or labels from the backend contract.
Internal endpoints, tokens, and provider schemas are never modelled for display.

## RequestState

```text
idle -> loading -> success
idle -> loading -> failure
failure -> loading (manual retry only)
loading -> idle (new conversation)
success -> loading (next message)
```

Only one request is active at a time. A failure retains the unsent text in volatile state
for manual retry; it is cleared when the view is reloaded or a new conversation starts.

## BackendError

Safe UI representation of an RFC 7807 error:

- `status`: optional known HTTP status category
- `message`: localized, user-facing text selected by the frontend
- `retryable`: true for a failed send that can be retried explicitly

The frontend does not display raw `detail`, stack traces, exception names, URLs, or unknown
fields from a problem response.

## State Transitions

1. **Initial load**: read one storage key; reuse a valid ID or create an in-memory/new stored
   ID; start with empty visible messages.
2. **Submit**: validate text, snapshot current session generation and preferences, enter
   loading, and send one request.
3. **Success**: append one assistant message with returned metadata and clear the input.
4. **Failure**: keep the typed text, enter failure, and expose one manual retry action.
5. **Retry**: enter loading and send exactly one request using the preserved text and current
   session/preferences.
6. **New conversation**: increment generation, cancel/ignore the old request, create and
   store a replacement ID when possible, clear visible messages and volatile failure state.
