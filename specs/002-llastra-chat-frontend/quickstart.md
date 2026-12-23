# Quickstart: La Llastra Chat Frontend

## Prerequisites

- Node.js and npm versions supported by the Angular release selected during implementation.
- The La Llastra backend running locally with its chat endpoint.
- No booking, AI, or provider credentials are required by the browser.

## Local setup

From the repository root:

```text
cd frontend
npm install
npm start
```

Open the local frontend URL printed by the start command. Configure the backend base URL
through `frontend/proxy.conf.json` for local development; do not commit credentials or
provider URLs. The development proxy forwards only `/api` requests to the local backend.

## Validation scenarios

1. **Basic chat**: Choose Spanish, select Hotel Rural, send a non-blank question, and
   confirm the guest message, assistant answer, sources, grounded/fallback status, and
   privacy notice are visible.
2. **Language history**: Send one message in Spanish, switch to English, send another, and
   confirm the earlier message is unchanged while the new request uses English.
3. **Accommodation context**: Send messages with Hotel Rural, Apartamentos, and no selection;
   confirm each new request reflects only its current selection.
4. **Session reuse**: Send a message, reload the page, and confirm the next request reuses
   the same session identifier without restoring message text.
5. **New conversation**: Select "New conversation" and confirm visible messages and failed
   input are cleared and a replacement session is used.
6. **Loading and duplicate prevention**: Delay the backend response and confirm a localized
   loading state is visible and repeated send actions do not create duplicate requests.
7. **Safe failure and retry**: Return an RFC 7807 error, confirm a localized safe error,
   preserved input, and manual retry; confirm no automatic retry occurs.
8. **Stale response**: Start a delayed request, select "New conversation", then release the
   delayed response; confirm it does not appear in the new conversation.
9. **Provider boundary**: Inspect browser network activity and confirm requests target only
   the configured backend origin.
10. **Keyboard accessibility**: Operate message entry, send, language, accommodation,
    retry, and new-conversation controls without a pointer.

## Automated validation

From `frontend/`:

```text
npm test
npm run build
```

The focused test suite should cover request mapping, state transitions, storage fallback,
safe problem handling, stale-response invalidation, and accessible control semantics. The
build must complete without committing generated output or local environment files.
