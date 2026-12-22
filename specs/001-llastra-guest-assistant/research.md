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
  only source attribution needed by the guest response.
- **Rationale**: PGVector provides similarity search alongside the relational store needed
  for conversation sessions. The RAG advisor supports retrieval filters and metadata useful
  for separating the two accommodations. Explicit allowlisting prevents user-controlled URL
  fetching and limits prompt-injection/SSRF exposure.
- **Alternatives considered**: A separate managed vector database or a second relational
  database; rejected to avoid extra services for the initial two-property knowledge base.
  Storing retrieved answers in the domain was rejected because RAG belongs in an outbound
  adapter.
- **Implementation constraint**: The exact official page URLs and crawl cadence are
  configuration inputs to verify before ingestion is enabled. No public/admin crawl endpoint
  is introduced.
- **Sources**:
  - https://docs.spring.io/spring-ai/reference/rag/index.html
  - https://docs.spring.io/spring-ai/reference/integrations/vector-stores/pgvector.html

### Conversation persistence and retention

- **Decision**: Use Spring AI Session API with its JDBC session repository backed by the same
  PostgreSQL instance. Give each conversation an opaque UUID session identifier. Set an
  expiry 30 days after activity by default, expose the retention period as configuration,
  and purge expired sessions and their cascading events.
- **Rationale**: The Session API stores an append-only, turn-aware event log and offers JDBC
  storage. Its documentation distinguishes durable conversation history from an in-memory
  prompt window. PostgreSQL keeps session storage and vector search operationally simple.
- **Alternatives considered**: In-memory history; rejected because it is lost on restart and
  cannot be shared across service instances. Separate conversation database; rejected as
  unnecessary for the defined scope.
- **Sources**:
  - https://docs.spring.io/spring-ai/reference/memory/session/index.html
  - https://docs.spring.io/spring-ai/reference/integrations/stores/session-jdbc.html

### MCP transport and read-only access

- **Decision**: Use Spring AI's Streamable-HTTP MCP client starter, configure named Mister
  Plan and Booking connections from environment-backed properties, apply request timeouts,
  and expose only an allowlist of lookup tools through the outbound port. Mister Plan wins
  conflicts; log a privacy-safe discrepancy event and do not confuse the guest.
- **Rationale**: Spring AI documents Streamable-HTTP as supported and deprecates SSE. Its MCP
  client documentation recommends the WebFlux transport implementation for production
  Streamable-HTTP connections. The framework warns that a shared MCP protocol session is
  not a per-user boundary; system-level service credentials and no guest-specific MCP
  session state are therefore assumed.
- **Alternatives considered**: SSE, rejected as deprecated; STDIO, rejected because the
  servers are remote integrations; exposing all discovered tools, rejected because the
  integration must be read-only.
- **Integration prerequisite**: Confirm vendor endpoints, authentication method, tool names,
  argument schemas, and server session semantics before enabling production connections.
- **Sources**:
  - https://docs.spring.io/spring-ai/reference/mcp/client/index.html
  - https://docs.spring.io/spring-ai/reference/mcp/client/transports.html

### LLM and embeddings provider boundary

- **Decision**: Use Spring AI `ChatModel` and `EmbeddingModel` interfaces only behind
  infrastructure adapters; keep the concrete provider and model identifiers in deployment
  configuration and secrets in environment/Kubernetes Secrets. Do not let provider types
  cross into domain/application code.
- **Rationale**: The feature request specifies Spring AI but does not select a model
  provider. Preserving the provider boundary avoids an unsupported vendor assumption and
  keeps provider choice replaceable. A provider and its data-processing terms must be chosen
  before production deployment.
- **Alternatives considered**: Hard-code a provider in the application/domain; rejected due
  to coupling and the absence of an approved provider in the specification.
- **Sources**:
  - https://docs.spring.io/spring-ai/reference/get-started/project-setup.html
  - https://docs.spring.io/spring-ai/reference/integrations/models/index.html

### Relational schema and migrations

- **Decision**: Use PostgreSQL JDBC and Flyway SQL migrations for application-owned schema.
  Enable pgvector as a database prerequisite; do not allow the application to drop or
  recreate the vector table at startup. Use the supported Spring AI JDBC session schema and
  migration strategy.
- **Rationale**: Versioned database changes make container deployments reproducible, while
  JDBC avoids an unnecessary ORM. PGVector schema initialization is opt-in in Spring AI
  documentation; destructive auto-initialization is not acceptable for deployment data.
- **Alternatives considered**: ORM-managed schema; rejected by the constitution's simplicity
  guidance. Automatic vector table recreation; rejected because it risks indexed knowledge.
- **Sources**:
  - https://docs.spring.io/spring-ai/reference/integrations/vector-stores/pgvector.html
  - https://docs.spring.io/spring-ai/reference/integrations/stores/session-jdbc.html

## Resolved Planning Assumptions

- No availability throughput or latency SLA is specified. Use configurable bounded timeouts,
  with MCP's documented 20-second default as the initial value; measure end-to-end response
  latency in validation rather than claiming an unsupported SLA.
- Official website URLs, provider endpoints, MCP endpoints/tool schemas, and credentials are
  deployment inputs, not committed values. Missing values disable the corresponding external
  adapter and produce a controlled fallback.
- A chat session ID is a high-entropy UUID generated by the client and sent in the request
  body; do not log it or treat it as an authentication mechanism.
- The LLM provider decision is intentionally kept outside the core and remains a
  pre-production operational choice, not a blocking domain/API design decision.
