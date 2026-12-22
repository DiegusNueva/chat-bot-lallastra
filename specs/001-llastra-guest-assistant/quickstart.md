# Quickstart: La Llastra AI Guest Assistant

This guide is the validation plan for the implementation. It does not imply the external
services or endpoint are implemented yet.

## Prerequisites

- Java 25.
- PostgreSQL with the pgvector extension available.
- The repository Maven Wrapper (`mvnw` or `mvnw.cmd`); no separately installed Maven is
  required.
- A configured Spring AI `ChatModel` and `EmbeddingModel` provider for live AI scenarios.
- Optional read-only Streamable-HTTP MCP endpoints for Mister Plan and Booking.
- Approved official accommodation website URLs configured in the web-source allowlist.

## Configuration

Provide database and external-service settings via environment variables or deployment
secrets. Do not commit credentials or real Secret manifests.

```text
DATABASE_URL
DATABASE_USERNAME
DATABASE_PASSWORD
CONTACT_PHONE
WHATSAPP_NUMBER
CONTACT_EMAIL
MCP_MISTER_PLAN_URL
MCP_BOOKING_URL
LLM_PROVIDER_API_KEY
KNOWLEDGE_SOURCE_URLS
SESSION_RETENTION_DAYS=30
```

The selected Spring AI provider may require provider-specific model, embedding, endpoint,
and API-key properties. Keep those values in environment-backed configuration. Missing
optional MCP or knowledge-source configuration must produce a safe fallback, not fabricated
results.

## Build and tests

On Windows PowerShell:

```powershell
.\mvnw.cmd test
```

On macOS/Linux:

```bash
./mvnw test
```

Run the PostgreSQL/pgvector integration tests with the project's Testcontainers-supported
test configuration. The test report should show passing unit, contract, architecture, and
integration tests; database integration tests must fail clearly if the required container
runtime is unavailable.

## Run locally

Start a local PostgreSQL/pgvector instance and configure the required environment variables.
Then run:

```powershell
.\mvnw.cmd spring-boot:run
```

or:

```bash
./mvnw spring-boot:run
```

The application should expose its API under `/api/v1/` and Actuator health/liveness/readiness
endpoints only as configured for the local profile.

## Validation scenarios

1. **Grounded web answer**: Ask a Spanish and an English question about each accommodation.
   The answer must match indexed page content and include a `web` source attribution.
2. **Ambiguous property**: Ask a question that could refer to either property without naming
   one. The assistant must ask a short clarification and must not present property-specific
   facts.
3. **Incomplete availability**: Ask for availability without dates or guest count. The
   assistant must ask for missing details and must make no MCP availability call.
4. **Read-only availability**: Send a complete query. The assistant must call only configured
   read-only MCP tools, prioritize Mister Plan, and mark availability as subject to
   confirmation when applicable.
5. **Source conflict/failure**: Return conflicting results or simulate timeouts. Mister Plan
   wins conflicts; errors produce a fallback with phone, WhatsApp, and email in configured
   priority order without exposing internal exceptions.
6. **Session retention**: Send multiple turns with one UUID session, verify relevant context
   is reused, then verify expiry is configurable and expired session history is purged.
7. **Security**: Submit overlong input, prompt-injection attempts, arbitrary URLs/tool names,
   and sensitive sample data. Inputs are bounded, internal instructions/secrets are not
   revealed, arbitrary integrations are not invoked, and logs contain no message text,
   session id, secret, or unnecessary personal data.
8. **HTTP contract**: Validate `POST /api/v1/chat` request/response bodies and RFC 7807
   `application/problem+json` errors against [contracts/chat-api.yaml](contracts/chat-api.yaml).
