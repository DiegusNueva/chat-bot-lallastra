# Implementation Plan: Guest Information v2

**Branch**: `005-guest-information-v2` | **Date**: 2026-12-27 | **Spec**: `specs/005-guest-information-v2/spec.md`

**Input**: Feature specification from `specs/005-guest-information-v2/spec.md`

## Summary

Add a curated, bilingual and versioned guest-information catalog for hotel and apartments. The data will be persisted through a new Flyway migration, retrieved through the existing `PropertyCatalogPort` and JDBC adapter, and converted into explicit `property-catalog` evidence before the assistant answers. The existing `POST /api/v1/chat` contract remains backward compatible; product and release metadata will identify the completed capability as `2.0.0`.

## Technical Context

**Language/Version**: Java 25

**Primary Dependencies**: Spring Boot, Spring AI, Spring JDBC, Flyway, PostgreSQL, Maven Wrapper

**Storage**: PostgreSQL, with a dedicated versioned guest-information catalog alongside the existing property, pricing, booking-policy and availability tables

**Testing**: JUnit 5, AssertJ, Mockito, Spring Boot integration/contract tests, ArchUnit, existing Maven test and quality checks

**Target Platform**: Linux container deployed to Kubernetes/EKS, with PostgreSQL as the runtime database

**Project Type**: Spring Boot web service with an Angular frontend already present in the repository

**Performance Goals**: Preserve the existing chat behavior and response characteristics; use indexed, bounded catalog queries and avoid additional external calls for curated facts

**Constraints**: Facts are curated and read-only at runtime; no prices, availability or booking rules may be altered; both Spanish and English answers must preserve all numeric and eligibility constraints; missing facts must produce the existing honest fallback

**Scale/Scope**: Two accommodations, a small fixed set of policies, schedules, services, transport options and nearby recommendations; relational tables are sufficient and a vector store is not required for this curated dataset

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Status | Evidence |
|---|---|---|
| I. Stack and Runtime | PASS | Uses Java 25, Spring Boot, Spring AI, Maven Wrapper and PostgreSQL already established by the project. |
| II. Hexagonal Architecture, SOLID and MVC | PASS | Adds domain-facing port methods, an outbound JDBC adapter and application-layer evidence handling without exposing persistence entities through REST. |
| III. AI, RAG and MCP | PASS | Curated facts are retrieved from the catalog and attributed as `property-catalog` evidence before the LLM; no facts are invented when data is absent. |
| IV. Code Style and API | PASS | Keeps the compatible `/api/v1/chat` endpoint, uses immutable DTOs/records where applicable, and preserves validation and global error handling. |
| V. Errors and Observability | PASS | Reuses existing safe fallback and error translation; no internal database details are exposed. |
| VI. Testing and Quality | PASS | Covers migration/retrieval, application behavior, language and accommodation boundaries, contract behavior and architecture rules. |
| VII. Security and Secrets | PASS | No secrets or credentials are added; runtime data is read-only and supplied by migrations. |
| VIII. Containers and Kubernetes | PASS | No new container or Kubernetes capability is needed; existing health, configuration and deployment behavior remains unchanged. |
| IX. SDD and Simplicity | PASS | This plan follows the approved specification and uses the existing catalog/retrieval path instead of adding an ORM, vector store or new API surface. |

## Project Structure

### Documentation (this feature)

```text
specs/005-guest-information-v2/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── chat-api-v2.yaml
└── tasks.md
```

### Source Code

```text
src/main/java/com/diegus/chatbotlallastra/
├── domain/
│   ├── model/
│   └── port/out/
│       └── PropertyCatalogPort.java
├── application/usecase/
│   └── AnswerKnowledgeQuestionUseCase.java
├── infrastructure/
│   ├── inbound/rest/
│   │   ├── ChatController.java
│   │   └── ChatDtos.java
│   └── outbound/persistence/
│       └── PropertyCatalogJdbcAdapter.java
└── ...

src/main/resources/db/migration/
└── V10__create_and_seed_guest_information_catalog.sql

src/test/java/com/diegus/chatbotlallastra/
├── application/
├── contract/
├── infrastructure/
└── architecture/
```

**Structure Decision**: Keep the existing single Spring Boot service and hexagonal package layout. Add only a dedicated Flyway catalog migration, domain/application retrieval contracts, JDBC mapping, focused tests, and release documentation. The frontend remains unchanged functionally because the existing chat API already serves its requests.

## Phase 0: Research Summary

Repository research is recorded in `research.md`. The main decisions are:

1. Use new versioned guest-information tables instead of modifying pricing or availability tables.
2. Keep the public route at `/api/v1/chat` because the response shape is backward compatible; identify the product release as `2.0.0` in Maven/OpenAPI/release metadata.
3. Retrieve facts deterministically through `PropertyCatalogPort` and provide localized evidence to the existing answer use case.
4. Use relational structured fields for recommendation labels and walking-time metadata; do not add a vector store or ORM for this small curated dataset.

## Phase 1: Design Summary

- `data-model.md` defines `InformationVersion`, `AccommodationFact` and `NearbyRecommendation`, including scope, category, localization and validation rules.
- `contracts/chat-api-v2.yaml` documents the compatible chat request/response behavior and grounded-answer examples.
- `quickstart.md` provides test, migration, restart-persistence and representative Spanish/English validation scenarios.

## Post-Design Constitution Check

| Principle | Status | Design confirmation |
|---|---|---|
| I. Stack and Runtime | PASS | The design uses existing Java 25/Spring Boot/Spring AI/Maven/PostgreSQL capabilities only. |
| II. Hexagonal Architecture, SOLID and MVC | PASS | Persistence remains behind `PropertyCatalogPort`; the controller contract is unchanged and no domain type leaks into REST. |
| III. AI, RAG and MCP | PASS | Retrieval is deterministic and catalog-backed; localized evidence and safe fallback remain mandatory. |
| IV. Code Style and API | PASS | No breaking endpoint is introduced; the contract keeps `/api/v1/chat` and the existing validation/error envelope. |
| V. Errors and Observability | PASS | The design introduces no new client-visible internal errors or sensitive logging. |
| VI. Testing and Quality | PASS | The quickstart and planned tasks cover exact constraints, language, scope, persistence and regressions. |
| VII. Security and Secrets | PASS | The migration contains curated public guest information only and no credentials. |
| VIII. Containers and Kubernetes | PASS | Runtime manifests need no structural change; deployment validation remains a release gate. |
| IX. SDD and Simplicity | PASS | All design artifacts are derived from the feature spec and avoid new infrastructure. |

## Complexity Tracking

No constitution violations require justification.
