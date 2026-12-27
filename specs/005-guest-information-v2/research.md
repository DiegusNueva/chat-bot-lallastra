# Research: Guest Information v2

## Existing persistence and migration pattern

**Decision**: Add a new sequential Flyway migration after the current catalog migrations. Do not edit applied migrations or overload price, season, room, apartment or booking-policy tables.

**Rationale**: The repository already uses PostgreSQL and Flyway for the property catalog. A dedicated catalog keeps guest facts independently deployable and prevents a content update from changing pricing or availability behavior. It also supports the requirement that facts survive restarts and can be updated without unrelated data changes.

**Alternatives considered**:

- Editing `V5`, `V7` or another applied migration: rejected because it is unsafe for existing environments.
- Storing facts in application properties: rejected because it is not database-persistent or queryable.
- Adding an ORM: rejected because Spring JDBC and the existing adapter are sufficient and the constitution prioritizes simplicity.

## Fact and recommendation modeling

**Decision**: Model a published information version, structured accommodation facts and nearby recommendations. Store Spanish and English content in the catalog records, with explicit category, accommodation scope and stable keys. Keep optional walking minutes, recommendation labels and location context as structured recommendation fields.

**Rationale**: The supplied data includes exact constraints (4 nights, 7 kg, 15:00, 20:00), shared services, accommodation-specific policies, and recommendations with special labels. Structured fields make association and validation testable while localized content preserves the exact business wording in both supported languages.

**Alternatives considered**:

- One unstructured paragraph per accommodation: rejected because it makes scope, category and recommendation association difficult to validate.
- One row per language for every fact: possible, but less compact for this fixed two-language catalog and more likely to create incomplete locale pairs.
- Vector search: rejected because this is a small, curated and deterministic dataset; keyword/intent routing plus indexed relational lookup is more reliable.

## Grounding and retrieval

**Decision**: Extend `PropertyCatalogPort` and `PropertyCatalogJdbcAdapter` with a guest-information query. Expand the existing catalog-question routing to recognize policy, schedule, service, transport and recommendation questions. Build explicit `property-catalog` evidence and let the existing answer use case produce the final localized response.

**Rationale**: This preserves the current hexagonal architecture, source attribution and safe fallback behavior. Deterministic retrieval prevents the model from inventing pet limits, late-arrival guarantees or accommodation associations.

**Alternatives considered**:

- Send every new question directly to the LLM: rejected because the model would not be grounded in the newly persisted facts.
- Add a second REST endpoint: rejected because the existing chat contract already supports natural-language questions and a new endpoint would create unnecessary client and deployment work.
- Put all formatting in the controller: rejected because it violates thin-controller and application-layer responsibilities.

## API and release versioning

**Decision**: Keep `/api/v1/chat` as the public API route and update product/release metadata to `2.0.0` after validation. Document the compatibility and new grounded-answer examples in the feature contract.

**Rationale**: The feature adds knowledge, not a breaking request or response shape. Keeping the route avoids breaking the Angular client and existing integrations. A Maven/OpenAPI/release version identifies the product release independently from the URL version.

**Alternatives considered**:

- Rename the route to `/api/v2/chat`: rejected because no breaking contract change is required by the specification.
- Use only a Git tag without project metadata: rejected because the release would not be identifiable from the built application and API documentation.

## Validation and deployment

**Decision**: Validate with focused unit tests, JDBC/migration integration tests, contract tests, regression tests for existing price/availability behavior, architecture checks and the repository CI workflow before promoting the release.

**Rationale**: The feature changes persistence and answer routing, so both database survival and no-regression behavior must be checked. Existing CI already covers tests, SAST, SCA and container scanning; no new security tool is necessary.

**Alternatives considered**:

- Manual browser checks only: rejected because they cannot prove exact policy constraints, bilingual consistency or restart persistence.
- Full end-to-end deployment before local tests: rejected because it is slower and obscures failures that can be caught in the Maven suite.
