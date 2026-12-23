# Research: La Llastra AI Guest Assistant

**Date**: 2026-12-22

## Decisions

### Compatible framework and AI versions

- **Decision**: Keep the repository's Spring Boot 4.2.1 parent and Java 25 target. Import the
  latest stable Spring AI 2.1.x BOM compatible with Spring Boot 4.2.x; use release artifacts,
  not snapshots.
- **Rationale**: The repository already targets Java 25 and Boot 4.2.1. Spring AI's current
  project setup documentation states that Spring AI 2.1.x requires Spring Boot 4.2.x and
  Java 17 or later. Boot 4.2.0 documentation states compatibility through Java 27.
- **Alternatives considered**: Downgrade to an earlier Spring Boot/Spring AI generation;
  rejected because the existing project is already on the compatible newer baseline.
- **Sources**:
  - https://docs.spring.io/spring-boot/system-requirements.html
  - https://docs.spring.io/spring-ai/reference/get-started/project-setup.html

### RAG and knowledge ingestion

- **Decision**: Use Spring AI's `VectorStore` abstraction with the PGVector starter and
  PostgreSQL. Build an allowlisted web ingestion adapter: fetch only configured official
  accommodation pages, extract readable text, split into documents, add accommodation and
  source metadata, and create embeddings. Use Spring AI's RAG retrieval advisor and return
  only source attribution needed by the guest response. Perform initial ingestion, then
  schedule refresh attempts at least once every 24 hours using Spring's native scheduling
  support. Reuse content hashes to avoid re-indexing unchanged pages.
- **Rationale**: PGVector provides similarity search alongside the relational store needed
  for conversation sessions. The RAG advisor supports retrieval filters and metadata useful
  for separating the two accommodations. Explicit allowlisting prevents user-controlled URL
  fetching and limits prompt-injection/SSRF exposure. A daily refresh follows SC-015 while
  keeping page retrieval off the guest request path.
- **Alternatives considered**: A separate managed vector database or a second relational
  database; rejected to avoid extra services for the initial two-property knowledge base.
  Manual-only refresh does not meet the daily cadence, and fetching web pages on every guest
  question would bypass the required indexed RAG flow and add request latency. Storing
  retrieved answers in the domain was rejected because RAG belongs in an outbound adapter.
- **Implementation constraint**: Configure the hotel and apartment source URLs through
  `HOTEL_WEBSITE_URL` and `APARTMENTS_WEBSITE_URL`; optional sitemap inputs are
  `HOTEL_SITEMAP_URL` and `APARTMENTS_SITEMAP_URL`. Keep actual URLs out of committed
  documentation/config examples and do not introduce a public/admin crawl endpoint.
- **Sources**:
  - https://docs.spring.io/spring-ai/reference/rag/index.html
  - https://docs.spring.io/spring-ai/reference/integrations/vector-stores/pgvector.html
  - https://docs.spring.io/spring-boot/reference/features/task-execution-and-scheduling.html

### Conversation persistence and retention

- **Decision**: Use a JDBC adapter backed by the existing PostgreSQL instance to store only
  the minimal conversation context and source-attribution audit data. Set fixed sliding
  expiration to 30 days from `lastActivityAt`; refresh on each interaction, reject expired
  context even before cleanup, and run a daily purge for sessions inactive for more than
  30 days. Reusing an expired session ID starts with empty context.
- **Rationale**: A shared PostgreSQL store survives restarts and works across service
  instances while meeting the data-minimization requirement and keeping the privacy notice
  consistent with the retention behavior.
- **Alternatives considered**: Spring AI's append-only session event store; rejected because
  persisting full user/assistant messages exceeds the minimum context and audit data required.
  In-memory history; rejected because it is lost on restart and cannot be shared across service
  instances. Separate conversation database; rejected as unnecessary for the defined scope.
- **Sources**:
  - https://docs.spring.io/spring-ai/reference/memory/session/index.html
  - https://docs.spring.io/spring-ai/reference/integrations/stores/session-jdbc.html

### MCP transport and read-only access

- **Decision**: Use Spring AI's Streamable-HTTP MCP client starter. Configure Mister Plan
  through `MISTERPLAN_MCP_URL`, `MISTERPLAN_MCP_TOKEN`, and `MISTERPLAN_MCP_ENABLED`, with
  local/test disabled when the token is absent. Use the official Booking MCP server as the
  principal Booking integration via `BOOKING_MCP_URL`, `BOOKING_API_KEY`, and
  `BOOKING_AFFILIATE_ID`; select `OFFICIAL`, `APIFY`, or `BOTH` through `BOOKING_PROVIDER`.
  Implement Apify as an independent optional read-only adapter using its own token, actor ID,
  enable flag, and optional base URL. Discover MCP tools dynamically with `tools/list` and map
  only compatible read-only availability capabilities to the outbound port; do not hardcode
  tool names or vendor schemas. Apply the 2-second connect, 5-second read, and 20-second total
  chat deadlines to all MCP/Apify calls. Mister Plan wins operational conflicts; log a
  privacy-safe discrepancy event and do not confuse the guest.
- **Rationale**: Spring AI documents Streamable-HTTP as supported and deprecates SSE. Its MCP
  client documentation recommends the WebFlux transport implementation for production
  Streamable-HTTP connections. The framework warns that a shared MCP protocol session is
  not a per-user boundary; system-level service credentials and no guest-specific MCP
  session state are therefore assumed.
- **Alternatives considered**: SSE, rejected as deprecated; STDIO, rejected because the
  servers are remote integrations; statically defining vendor tool schemas, rejected because
  the implementation must discover and map the runtime capability safely.
- **Integration prerequisite**: Verify the configured endpoints, authentication scopes,
  discovered tool schemas, read-only capability, and server session semantics before enabling
  production connections. On missing credentials, disabled routes, unavailable/incompatible
  schemas, or timeouts, use the configured contact fallback.
- **Sources**:
  - https://docs.spring.io/spring-ai/reference/mcp/client/index.html
  - https://docs.spring.io/spring-ai/reference/mcp/client/transports.html

### LLM and embeddings provider boundary

- **Decision**: Include the Spring AI OpenAI and Ollama model starters. Use Ollama by default
  for the local profile (`llama3.1` chat, `nomic-embed-text` embeddings) and OpenAI by default
  for production (`gpt-4o-mini` chat, `text-embedding-3-small` embeddings). Allow chat and
  embedding provider selection independently through `AI_CHAT_PROVIDER` and
  `AI_EMBEDDING_PROVIDER`, with URLs, model names, and API credentials from environment-backed
  configuration. Keep domain/application dependent only on Java outbound ports such as
  `ChatModelPort` and `KnowledgeEmbeddingPort`; confine Spring AI and vendor APIs to
  infrastructure adapters. Use 768 dimensions for both embedding providers; request 768 output
  dimensions from OpenAI so its vectors match the default Ollama embedding size and shared
  PGVector schema.
- **Rationale**: Ollama provides a no-API-key local development path, while OpenAI is the
  selected production/cloud option. Explicit ports preserve the hexagonal boundary and
  allow either provider to be replaced without changing core behavior. Mocked adapter tests
  verify configuration without real keys or network access. A single vector dimension avoids
  incompatible persisted embeddings when deployments switch providers.
- **Alternatives considered**: Leave the provider unspecified, rejected because it blocks
  reproducible setup; couple the domain/application to vendor APIs, rejected because it
  violates the architecture boundary. Provider starters are included together and selected
  explicitly in infrastructure configuration rather than relying on ambiguous auto-wiring.
  Separate vector tables per provider were rejected as unnecessary for the single active
  knowledge index.
- **Sources**:
  - https://docs.spring.io/spring-ai/reference/get-started/project-setup.html
  - https://docs.spring.io/spring-ai/reference/integrations/models/index.html

### Relational schema and migrations

- **Decision**: Use PostgreSQL JDBC and Flyway SQL migrations for application-owned schema.
  Enable pgvector as a database prerequisite; do not allow the application to drop or
  recreate the vector table at startup. Use application-owned tables for minimal session
  context and audit data; do not use Spring AI's session event schema or persist full
  conversation history.
- **Rationale**: Versioned database changes make container deployments reproducible, while
  JDBC avoids an unnecessary ORM. PGVector schema initialization is opt-in in Spring AI
  documentation; destructive auto-initialization is not acceptable for deployment data.
- **Alternatives considered**: ORM-managed schema; rejected by the constitution's simplicity
  guidance. Automatic vector table recreation; rejected because it risks indexed knowledge.
- **Sources**:
  - https://docs.spring.io/spring-ai/reference/integrations/vector-stores/pgvector.html
  - https://docs.spring.io/spring-ai/reference/integrations/stores/session-jdbc.html

### Read-only lodging catalog and seasonal rates

- **Decision**: Add application-owned relational tables for accommodation identity, hotel
  rooms, apartments, and each unit's seasonal prices through Flyway. Seed the supplied
  reference records in a one-time migration after the existing V1/V2 migrations. Query them
  through a dedicated JDBC outbound adapter with fixed, parameterized SQL; do not expose
  catalog mutations or generate SQL from guest text. Activate this catalog route when both
  Booking and Mister Plan are disabled, while retaining website RAG for facts outside the
  catalog.
- **Rationale**: The repository already configures one PostgreSQL datasource, Flyway, and
  JDBC, and the spec requires the persisted data to be a safe read-only fallback for that
  mode. Versioned migrations apply the schema and seed deterministically to the existing
  database without reinitializing the session tables or PGVector index. Parameterized
  queries keep user wording out of SQL.
- **Alternatives considered**: A separate database/service or an ORM-managed catalog were
  rejected because the dataset is small and the existing PostgreSQL/JDBC setup suffices.
  Treating `habitacion.disponible` as date-based availability was rejected because no
  reservation or occupancy calendar exists. Inferring seasonal date ranges or combining
  supplements into totals was rejected because the spec supplies neither rule.
- **Sources**:
  - Existing repository setup: `src/main/resources/application.properties`,
    `src/main/resources/db/migration/V1__create_session_schema.sql`, and
    `V2__create_pgvector_schema.sql`.
  - Spring JDBC reference: https://docs.spring.io/spring-framework/reference/data-access/jdbc.html
  - Spring Boot database initialization: https://docs.spring.io/spring-boot/how-to/data-initialization.html
  - PostgreSQL constraints: https://www.postgresql.org/docs/current/ddl-constraints.html

## Resolved Planning Assumptions

- No throughput SLA is specified. Use the specified environment-configurable limits: 2-second
  connect for all external adapters; 15-second LLM, 3-second RAG, and 5-second MCP read
  timeouts; and a 20-second total chat-use-case deadline. Cancel calls when their applicable
  deadline expires and test adapter-specific fallbacks for both Ollama and OpenAI; do not
  treat 20 seconds as an MCP timeout.
- Website URLs, MCP/Apify endpoints, credentials, affiliate identifiers, and actor identifiers
  are supplied through environment-backed configuration; do not commit runtime endpoints or
  secrets. Missing credentials disable or prevent enabling the corresponding adapter and
  produce a controlled fallback.
- A chat session ID is a high-entropy UUID generated by the client and sent in the request
  body; do not log it or treat it as an authentication mechanism.
- Provider defaults and overrides are defined in the local/production profiles; real
  credentials remain deployment inputs and must never be committed.
