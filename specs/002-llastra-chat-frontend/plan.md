# Implementation Plan: La Llastra Chat Frontend

**Branch**: `002-llastra-chat-frontend` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md)

## Summary

Build a single-screen guest chat frontend under `frontend/`. It will use the existing
versioned chat contract through one typed backend client, keep UI state local, persist only
the opaque session identifier in browser storage, and expose explicit loading, safe error,
retry, and new-conversation states. The frontend will never connect directly to booking,
availability, AI, or other external providers.

## Technical Context

**Language/Version**: TypeScript with strict compiler settings; Angular current stable release
at implementation time, pinned in `frontend/package.json`

**Primary Dependencies**: Angular standalone components, Angular signals, Angular HttpClient,
native browser Web Storage and `crypto.randomUUID`

**Storage**: Browser `localStorage` for the opaque session identifier only; messages and
failed input remain in memory

**Testing**: Angular unit/component tests with the repository's JavaScript test runner and
DOM-oriented assertions; HTTP interactions use deterministic request stubs

**Target Platform**: Modern desktop and mobile browsers served from the same application
deployment or an explicitly configured allowed origin

**Project Type**: Single-page web application

**Performance Goals**: Render the initial conversation shell within 2 seconds on a normal
broadband connection; reflect loading state immediately after send; never issue duplicate
backend requests for one user action

**Constraints**: Only the existing `/api/v1/chat` backend may be contacted; message input
is limited to the backend contract's 4,000-character maximum; no credentials or provider
URLs in frontend code; no message persistence or offline queue

**Scale/Scope**: One responsive conversation screen, two UI languages, three accommodation
choices, one active request per session, and no authenticated user accounts

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Status | Evidence |
|-----------|--------|----------|
| I. Stack and runtime | PASS | Uses Angular current stable, standalone components, signals, and strict TypeScript as required by the constitution. |
| II. Hexagonal/SOLID boundaries | PASS | UI state and backend access are separated behind a typed client; no provider integration is placed in the browser. |
| III. AI/RAG/MCP boundaries | PASS | The frontend only renders backend results and never calls AI, RAG, MCP, Mister Plan, Booking, or Apify directly. |
| IV. Code style and API | PASS | The versioned REST contract is consumed through explicit request/response types and constructor-injected services. |
| V. Errors and observability | PASS | Only localized safe errors reach guests; no stack traces, secrets, or sensitive diagnostics are displayed or logged. |
| VI. Testing and quality | PASS | Critical state transitions, request mapping, storage fallback, and accessibility semantics have focused tests. |
| VII. Security and secrets | PASS | No authentication secrets or provider credentials are stored in the frontend; only an opaque session ID is persisted. |
| VIII. Containers and Kubernetes | PASS | Frontend packaging/deployment remains compatible with the repository's existing container boundary and does not add secrets to manifests. |
| IX. SDD and simplicity | PASS | The feature has its own specification, plan, contract, quickstart, and task flow with no unnecessary provider abstraction. |

## Project Structure

### Documentation (this feature)

```text
specs/002-llastra-chat-frontend/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── chat-backend.md
├── checklists/
│   ├── requirements.md
│   └── ux.md
└── tasks.md
```

### Source Code (repository root)

```text
frontend/
├── package.json
├── package-lock.json
├── angular.json
├── proxy.conf.json
├── tsconfig.json
├── public/
│   └── ...
└── src/
    ├── main.ts
    ├── styles.css
    └── app/
        ├── app.component.ts
        ├── app.component.html
        ├── app.component.css
        ├── chat/
        │   ├── chat.models.ts
        │   ├── chat-api.client.ts
        │   ├── chat-session.store.ts
        │   └── chat-state.service.ts
        ├── shared/
        │   ├── ui-text.ts
        │   └── safe-error.ts
        └── app.component.spec.ts
```

`frontend/src/app` owns presentation and frontend state. `chat-api.client.ts` is the only
outbound backend boundary. No frontend module may contain a booking, AI, MCP, or provider
client.

**Structure Decision**: Use one standalone Angular application in `frontend/` with a
feature-local chat state boundary. Keep the existing Spring Boot backend under `src/`
unchanged except for any CORS configuration needed to allow the explicitly configured
frontend origin.

## Phase 0: Research Decisions

Research is captured in [research.md](research.md). The decisions resolve the only
implementation unknowns without changing the user-facing scope:

- Angular standalone components and signals are mandatory from the constitution.
- `Accept-Language` carries the selected language because the existing backend derives its
  locale from the request locale while the JSON body carries only session/message/context.
- A typed manual boundary is sufficient for the single existing endpoint; generated clients
  would add tooling without value for this feature.
- A monotonically increasing conversation generation prevents stale responses after a new
  conversation without persisting message history.

## Phase 1: Design Outputs

- [data-model.md](data-model.md) defines message, preference, session, response metadata,
  request state, and stale-request lifecycle rules.
- [contracts/chat-backend.md](contracts/chat-backend.md) defines the frontend-to-backend
  mapping and safe error handling while referencing the canonical backend OpenAPI contract.
- [quickstart.md](quickstart.md) defines local setup and deterministic validation scenarios.

## Complexity Tracking

No constitution violations or additional architectural projects are required.
