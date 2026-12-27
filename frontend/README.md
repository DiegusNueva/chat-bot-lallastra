# La Llastra chat frontend

Standalone Angular 22 frontend for the existing La Llastra backend.

## Local development

```text
Node.js >= 24.15.0
npm install
npm start
```

The development server runs on `http://localhost:4200`. `proxy.conf.json` forwards only
`/api` requests to `http://localhost:8080`; the browser never contacts booking, AI, Mister
Plan, Apify, or other providers directly.

## Commands

```text
npm start
npm test
npm run build
npm run typecheck
```

## Container image

The production image is built with `Dockerfile`, serves the Angular SPA on
port `8080`, and exposes `/healthz` for Kubernetes probes. In the development
cluster, the shared Ingress serves the frontend from `/` and routes `/api` and
`/actuator` to the Spring Boot backend.

## Privacy and storage

Only the opaque session identifier is stored in `localStorage` under
`llastra_chat_session_id`. Messages, failed input, preferences, credentials, and provider
URLs are not persisted by the frontend. Backend errors are reduced to localized safe text.
