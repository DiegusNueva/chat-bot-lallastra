# Quickstart: La Llastra AI Guest Assistant

This guide is the validation plan for the implementation. It does not imply the external
services or endpoint are implemented yet.

## Prerequisites

- Java 25.
- PostgreSQL with the pgvector extension available.
- The repository Maven Wrapper (`mvnw` or `mvnw.cmd`); no separately installed Maven is
  required.
- Ollama running locally for live local AI scenarios, or OpenAI credentials for production
  scenarios. Unit tests use mocked model adapters and require neither API keys nor network.
- Read-only Streamable-HTTP configuration for Mister Plan and official Booking; Apify is an
  optional third-party Booking source.
- Approved official accommodation website URLs configured in the web-source allowlist.

## Configuration

Provide database and external-service settings via environment variables or deployment
secrets. Do not commit credentials, runtime URLs other than the permitted safe official
Booking default, actor/affiliate identifiers, or real Secret manifests. `BOOKING_MCP_URL`
defaults to the public official Booking MCP endpoint `https://demandapi-mcp.booking.com`;
the documentation examples
intentionally show only empty placeholders.

```text
DATABASE_URL
DATABASE_USERNAME
DATABASE_PASSWORD
CONTACT_PHONE
WHATSAPP_NUMBER
CONTACT_EMAIL
HOTEL_WEBSITE_URL
APARTMENTS_WEBSITE_URL
HOTEL_SITEMAP_URL
APARTMENTS_SITEMAP_URL
MISTERPLAN_MCP_URL
MISTERPLAN_MCP_TOKEN
MISTERPLAN_MCP_ENABLED=false
BOOKING_MCP_URL
BOOKING_API_KEY
BOOKING_AFFILIATE_ID
BOOKING_MCP_ENABLED=false
BOOKING_PROVIDER=OFFICIAL
APIFY_API_TOKEN
APIFY_BOOKING_ACTOR_ID
APIFY_BOOKING_BASE_URL
APIFY_ENABLED=false
AI_CHAT_PROVIDER=ollama
AI_EMBEDDING_PROVIDER=ollama
OLLAMA_BASE_URL
OLLAMA_CHAT_MODEL=llama3.1
OLLAMA_EMBEDDING_MODEL=nomic-embed-text
OPENAI_API_KEY
OPENAI_BASE_URL
OPENAI_CHAT_MODEL=gpt-4o-mini
OPENAI_EMBEDDING_MODEL=text-embedding-3-small
PRIVACY_NOTICE_TEXT
PRIVACY_NOTICE_VERSION
PRIVACY_NOTICE_URL
CONNECT_TIMEOUT_MS=2000
LLM_TIMEOUT_MS=15000
RAG_TIMEOUT_MS=3000
MCP_TIMEOUT_MS=5000
CHAT_TIMEOUT_MS=20000
```

The `local` profile defaults chat and embeddings to Ollama; use `AI_CHAT_PROVIDER=openai` and
`AI_EMBEDDING_PROVIDER=openai` (or the `prod` profile defaults) for OpenAI. Provider, base URL,
and model settings are environment-configurable. Supply `OPENAI_API_KEY` only through the
environment or a deployment Secret; never commit it. Missing optional MCP or knowledge-source
configuration must produce a safe fallback, not fabricated results.

Select Booking through `BOOKING_PROVIDER=OFFICIAL`, `APIFY`, or `BOTH` (default: `OFFICIAL`).
Keep integrations disabled in local/test without their required credentials; enable Apify
only when intentionally selected.

The required `PRIVACY_NOTICE_TEXT`, `PRIVACY_NOTICE_VERSION`, and `PRIVACY_NOTICE_URL`
settings populate the notice returned by the API. Its text must include the FR-024
guest-facing notice (the 30-day period is fixed, not an environment override). Spanish:
“Conservamos el estado mínimo necesario para mantener el
contexto de esta conversación durante 30 días desde tu última actividad. Después se elimina;
si vuelves a usar el mismo identificador de sesión, la conversación empieza sin el contexto
anterior.” English: “We keep only the minimum state needed for conversation context for
30 days after your last activity. It is then deleted; if you reuse the same session ID, the
conversation starts without its previous context.”

### Local IntelliJ and GitHub environments

Set variables in an IntelliJ Run/Debug configuration's environment-variable field. Keep
tokens, API keys, database passwords, and the affiliate ID in a local secret manager or
untracked developer environment; never put them in shared run configurations or source files.
For local/test runs without credentials, keep Mister Plan, Booking, and Apify disabled.

For GitHub Actions, configure separate development and production Environments. Store
non-sensitive endpoint/selection/model/enable/source values in **Variables** and
`OPENAI_API_KEY`, `MISTERPLAN_MCP_TOKEN`, `BOOKING_API_KEY`, `BOOKING_AFFILIATE_ID`,
`APIFY_API_TOKEN`, and `DATABASE_PASSWORD` in **Secrets**. Enable each integration only in
environments with its required credentials. `APIFY_ENABLED` remains false unless the Apify
source is intentionally selected.

| GitHub/IntelliJ Variables (non-secret) | GitHub Secrets / local secret store |
|---|---|
| `DATABASE_URL` (without embedded credentials), `DATABASE_USERNAME` | `DATABASE_PASSWORD` |
| `AI_CHAT_PROVIDER`, `AI_EMBEDDING_PROVIDER`, `OLLAMA_BASE_URL`, `OLLAMA_CHAT_MODEL`, `OLLAMA_EMBEDDING_MODEL` | `OPENAI_API_KEY` |
| `OPENAI_BASE_URL`, `OPENAI_CHAT_MODEL`, `OPENAI_EMBEDDING_MODEL` | `MISTERPLAN_MCP_TOKEN` |
| `MISTERPLAN_MCP_URL`, `MISTERPLAN_MCP_ENABLED` | `BOOKING_API_KEY`, `BOOKING_AFFILIATE_ID` |
| `BOOKING_MCP_URL`, `BOOKING_MCP_ENABLED`, `BOOKING_PROVIDER` | `APIFY_API_TOKEN` |
| `APIFY_BOOKING_ACTOR_ID`, `APIFY_BOOKING_BASE_URL`, `APIFY_ENABLED` |  |
| `HOTEL_WEBSITE_URL`, `APARTMENTS_WEBSITE_URL`, `HOTEL_SITEMAP_URL`, `APARTMENTS_SITEMAP_URL` |  |
| `CONNECT_TIMEOUT_MS`, `LLM_TIMEOUT_MS`, `RAG_TIMEOUT_MS`, `MCP_TIMEOUT_MS`, `CHAT_TIMEOUT_MS`, contact settings |  |

The following `application.yml` fragment is illustrative only; environment values, not
committed credentials or endpoint strings, supply runtime configuration:

```yaml
integrations:
  mister-plan:
    enabled: ${MISTERPLAN_MCP_ENABLED:}
    url: ${MISTERPLAN_MCP_URL:}
    token: ${MISTERPLAN_MCP_TOKEN:}
  booking:
    enabled: ${BOOKING_MCP_ENABLED:}
    provider: ${BOOKING_PROVIDER:}
    url: ${BOOKING_MCP_URL:}
    api-key: ${BOOKING_API_KEY:}
    affiliate-id: ${BOOKING_AFFILIATE_ID:}
  apify:
    enabled: ${APIFY_ENABLED:}
    api-token: ${APIFY_API_TOKEN:}
    actor-id: ${APIFY_BOOKING_ACTOR_ID:}
    base-url: ${APIFY_BOOKING_BASE_URL:}
knowledge:
  hotel-website-url: ${HOTEL_WEBSITE_URL:}
  apartments-website-url: ${APARTMENTS_WEBSITE_URL:}
  hotel-sitemap-url: ${HOTEL_SITEMAP_URL:}
  apartments-sitemap-url: ${APARTMENTS_SITEMAP_URL:}
```

MCP adapters discover tool names and schemas dynamically through `tools/list`; no vendor tool
schema is committed. Only compatible read-only availability capabilities are mapped. A
missing credential, disabled integration, or absent/incompatible schema returns the configured
contact fallback in phone, WhatsApp, email order.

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
3. **Incomplete availability**: Ask for availability without dates or adult count. The
   assistant must ask for missing details and must make no MCP availability call.
4. **Read-only availability**: Send a complete query. The assistant must call only configured
   dynamically discovered read-only MCP capabilities using `checkIn`, `checkOut`, `adults`,
   `childrenAges` when required, and `accommodationType`; prioritize Mister Plan and mark
   availability as subject to confirmation when applicable.
5. **Source conflict/failure**: Return conflicting results or simulate timeouts at each
   configured connect/read limit and at the 20-second chat deadline. Verify cancellation,
   adapter-specific fallback, `grounded=false`/`fallback=true`, and logs containing only the
   adapter and reason without sensitive data. Mister Plan wins conflicts; errors produce a fallback with
   phone, WhatsApp, and email in configured priority order without exposing internal exceptions.
6. **Session retention**: Send multiple turns with one UUID session, verify relevant context
   is reused, then verify the fixed 30-day sliding expiry, daily cleanup, and empty context
   when an expired session ID is reused.
7. **Security**: Submit overlong input, prompt-injection attempts, arbitrary URLs/tool names,
   and sensitive sample data. Inputs are bounded, internal instructions/secrets are not
   revealed, arbitrary integrations are not invoked, and logs contain no message text,
   session id, secret, or unnecessary personal data.
8. **HTTP contract**: Validate `POST /api/v1/chat` request/response bodies and RFC 7807
   `application/problem+json` errors against [contracts/chat-api.yaml](contracts/chat-api.yaml).
9. **Provider configuration**: Verify local Ollama and production OpenAI defaults and
   environment overrides in configuration tests using mocked adapters; the tests must not
   require API keys or make network calls.
10. **Integration discovery and fallback**: Simulate dynamic `tools/list` responses, schema
    mismatch, missing credentials, disabled routes, and timeout for Mister Plan, official
    Booking, and Apify. Verify contact fallback, read-only behavior, Mister Plan precedence,
    and privacy-safe discrepancy logs.
11. **Website refresh**: Verify the initial ingestion and that the configured scheduler
    attempts a refresh at least once every 24 hours, as required by SC-015.
