# Quickstart: Guest Information v2

## Prerequisites

- Java 25 and the repository Maven Wrapper.
- Docker if the integration profile starts PostgreSQL through Testcontainers.
- A PostgreSQL instance configured with the same environment variables used by the existing application.
- The repository checked out on the commit that contains the feature.

## Run the focused validation

From the repository root:

```powershell
.\mvnw.cmd -DskipTests=false test
```

The suite must include the guest-information unit, persistence, contract and architecture tests, and all existing price, availability and booking-policy regressions must remain green.

## Validate migration and restart persistence

Start the application with the normal PostgreSQL configuration and allow Flyway to apply the new guest-information migration. Query the chat endpoint, restart the application without reseeding manually, and repeat the same questions. The answers must remain grounded and unchanged.

The migration must create the v2.0.0 information version and seed the supplied facts without changing existing price or availability rows.

## Representative Spanish requests

```powershell
curl.exe -X POST http://localhost:8080/api/v1/chat `
  -H "Accept-Language: es" `
  -H "Content-Type: application/json" `
  -d '{"sessionId":"11111111-2222-4333-8444-555555555555","message":"¿Cuál es la estancia mínima en temporada alta para los apartamentos?","accommodation":"apartamentos"}'

curl.exe -X POST http://localhost:8080/api/v1/chat `
  -H "Accept-Language: es" `
  -H "Content-Type: application/json" `
  -d '{"sessionId":"11111111-2222-4333-8444-555555555555","message":"¿Se admiten mascotas en el hotel?","accommodation":"hotel-rural"}'

curl.exe -X POST http://localhost:8080/api/v1/chat `
  -H "Accept-Language: es" `
  -H "Content-Type: application/json" `
  -d '{"sessionId":"11111111-2222-4333-8444-555555555555","message":"¿Dónde puedo cenar cerca de los apartamentos?","accommodation":"apartamentos"}'
```

Expected behavior:

- Each known answer is grounded and attributes `property-catalog`.
- The hotel answer rejects pets; the apartment answer allows one small pet under 7 kg.
- Hotel and apartment recommendations are not mixed.
- Late hotel arrival answers instruct the guest to contact the establishment and do not promise availability.

## Representative English request

```powershell
curl.exe -X POST http://localhost:8080/api/v1/chat `
  -H "Accept-Language: en" `
  -H "Content-Type: application/json" `
  -d '{"sessionId":"11111111-2222-4333-8444-555555555555","message":"What time is check-in for the apartments?","accommodation":"apartamentos"}'
```

The answer must preserve the 17:00 check-in and 12:00 check-out constraints in English and include the catalog attribution.

## Missing or ambiguous information

Ask a policy question without naming the accommodation when the policy differs, for example “¿Se admiten mascotas?”. The assistant must request the hotel or apartments context. For absent facts, unsupported pet conditions or unconfirmed operational details, it must return the existing explicit fallback rather than inventing an answer.

## Release validation

Before promotion:

1. Run the Maven suite and the repository CI checks for tests, SAST, SCA and container scanning.
2. Confirm the built service and API documentation identify version `2.0.0`.
3. Validate the representative requests against the deployed `develop` environment.
4. Promote the validated commit to `main` and create the `v2.0.0` release/tag only after all gates pass.

See `data-model.md` for catalog entities and `contracts/chat-api-v2.yaml` for the compatible API behavior.
