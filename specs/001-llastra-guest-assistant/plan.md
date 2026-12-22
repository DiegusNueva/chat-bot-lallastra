# Implementation Plan: La Llastra AI Guest Assistant

**Branch**: `001-llastra-guest-assistant` | **Date**: 2026-12-22 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/001-llastra-guest-assistant/spec.md`

## Summary

Build a Java 25 guest-support API for the Hotel Rural and Apartamentos. A versioned REST
endpoint will route conversational requests to curated website RAG, read-only MCP
availability lookups, or both. The design keeps the domain provider-agnostic behind
hexagonal ports, persists session history for a configurable 30 days, and degrades safely
when a source is unavailable. Initial persistence uses PostgreSQL with pgvector for both
vector search and session storage.

## Technical Context

**Language/Version**: Java 25

**Primary Dependencies**: Spring Boot 4.2.1 (already present; latest stable compatible
release at planning), Spring AI 2.1.x BOM, Spring MVC, Spring AI chat and embedding model
adapters, PGVector VectorStore, Spring AI MCP Streamable-HTTP client, Actuator, Jakarta
Bean Validation, JDBC, Flyway, JUnit 5, AssertJ, Mockito, ArchUnit, Testcontainers.

**Storage**: PostgreSQL with pgvector extension. JDBC-backed Spring AI sessions store the
append-only conversation history; pgvector stores curated web knowledge and embeddings.
Session history expires after 30 days by default, configurable through environment-backed
application properties. No ORM is planned.

**Testing**: JUnit 5, AssertJ, Mockito, ArchUnit; Spring MVC contract/integration tests and
PostgreSQL/pgvector integration tests with Testcontainers.

**Target Platform**: Containerized Linux server, runnable locally with the Maven Wrapper;
future Kubernetes deployment.

**Project Type**: Single backend web service. Angular is a future client and is not included
in this feature's source implementation.

**Performance Goals**: No throughput or latency SLA is specified. External-call deadlines
will be configurable; use the documented 20-second MCP request timeout as the initial
default and establish user-facing latency baselines during validation.

**Constraints**: All MCP operations are read-only. Mister Plan is authoritative for
operational availability; Booking is supplemental. User input and retrieved web content are
untrusted. Do not log message bodies, session identifiers, credentials, or personal data.
No authentication or reservation write operations are in scope. Configure CORS from an
explicit Angular-origin allowlist; do not enable wildcard origins or credentials by default.

**Scale/Scope**: One service serving two accommodations and one public chat endpoint. Traffic
volume and horizontal-scaling targets are not specified; persistent sessions must work
across service instances.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Gate | Result |
|---|---|---|
| I. Stack and Runtime | Java 25, compatible stable Spring Boot, Maven Wrapper, Spring AI | PASS |
| II. Hexagonal Architecture, SOLID and MVC | Pure Java domain; application use cases; separate inbound/outbound adapters; MVC only inbound REST | PASS |
| III. AI, RAG and MCP | Curated RAG, Mister Plan first, Booking supplemental, grounded answers, bounded calls | PASS |
| IV. Code Style and API | Constructor injection, records, `/api/v1/`, validation, ProblemDetail and global advice | PASS |
| V. Errors and Observability | No internal error leakage; Actuator probes; structured privacy-safe logs | PASS |
| VI. Testing and Quality | Unit tests, architecture rules and integration coverage for critical behavior | PASS |
| VII. Security and Secrets | No committed credentials; environment/Secret configuration; input and prompt-injection safeguards | PASS |
| VIII. Containers and Kubernetes | Non-root multi-stage image; health probes; non-sensitive config separate from secrets | PASS |
| IX. SDD and Simplicity | Spec-first workflow; PostgreSQL/JDBC reuse; no ORM or unnecessary abstraction | PASS |

No constitutional violations or exceptions are required.

## Project Structure

### Documentation (this feature)

```text
specs/001-llastra-guest-assistant/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── chat-api.yaml
│   └── mcp-adapters.md
└── tasks.md                 # Created by /speckit-tasks, not by this plan
```

### Source Code (repository root)

```text
src/
├── main/
│   ├── java/com/diegus/chatbotlallastra/
│   │   ├── domain/
│   │   │   ├── model/
│   │   │   ├── valueobject/
│   │   │   └── port/out/
│   │   ├── application/
│   │   │   ├── dto/
│   │   │   ├── port/in/
│   │   │   └── usecase/
│   │   └── infrastructure/
│   │       ├── inbound/rest/
│   │       ├── outbound/llm/
│   │       ├── outbound/mcp/
│   │       ├── outbound/knowledge/
│   │       ├── outbound/persistence/
│   │       └── configuration/
│   └── resources/
│       ├── application.properties
│       └── prompts/v1/
└── test/
    └── java/com/diegus/chatbotlallastra/
        ├── architecture/
        ├── domain/
        ├── application/
        ├── infrastructure/
        └── contract/
```

```text
Dockerfile
deploy/k8s/
├── deployment.yaml
├── service.yaml
└── configmap.yaml
```

Kubernetes credentials are referenced from externally managed Secret objects; no real Secret
values are committed. The Deployment defines non-root execution, resource requests/limits,
and Actuator-backed liveness/readiness probes.

**Structure Decision**: Keep the existing single Maven/Spring Boot application. Place
framework-free business models and outbound ports in `domain`, use cases and inbound ports
in `application`, and place Spring MVC, Spring AI, MCP, RAG, JDBC, and configuration code in
separate infrastructure adapters. The future Angular application is not introduced here.

## Complexity Tracking

No constitutional violations. PostgreSQL is shared by session history and vector search to
avoid introducing separate storage products. Flyway is justified for repeatable, ordered
database schema changes; Spring AI manages session event serialization and retrieval.
