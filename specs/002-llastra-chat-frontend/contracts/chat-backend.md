# Frontend-to-Backend Contract

The frontend consumes the canonical backend contract at
`specs/001-llastra-guest-assistant/contracts/chat-api.yaml`. This document records only
the client boundary and presentation rules for this feature.

## Request

`POST /api/v1/chat`

Headers:

- `Accept: application/json`
- `Accept-Language: es` or `en`, matching the selected language
- `Content-Type: application/json`

JSON body:

```json
{
  "sessionId": "opaque UUID",
  "message": "guest text",
  "accommodation": "hotel-rural"
}
```

`accommodation` is omitted when the guest selects "not specified". The first frontend
iteration does not send explicit dates, adult counts, or children's ages.

## Successful response

The frontend displays:

- `answer` as assistant text
- each `sources[].label` and optional guest-safe `sources[].reference`
- `grounded` and `fallback` as understandable status indicators
- `confirmationRequired` when present for availability information
- `privacyNotice.text`, `privacyNotice.version`, and `privacyNotice.url` (the backend field
  is named `url`, not `link`)

The frontend does not derive facts, alter backend policy wording, expose internal source
identifiers, or invent attribution when `sources` is empty.

## Error response

For `application/problem+json` responses, the frontend maps the response to a localized
generic message based on the status category. It may use the status to decide whether retry
is useful, but it never displays raw `detail`, exception names, stack traces, secrets, URLs,
or unknown fields.

Network failures and malformed responses use the same safe error boundary. Retry is always
explicit and manual.

## Boundary guarantees

- The browser communicates only with the backend endpoint above.
- No browser code receives or stores provider credentials.
- No browser code contacts Mister Plan, Booking, Apify, AI providers, or MCP endpoints.
- The backend remains authoritative for assistant language, sources, grounding, fallback,
  confirmation, and privacy-notice content. If the returned notice contains both supported
  languages, the frontend may display only the segment matching the selected language without
  translating or rewriting it.
