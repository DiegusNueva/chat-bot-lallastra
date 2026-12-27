# Quickstart: Hotel Booking Channel Rules

> **Historical quickstart:** The pre-V12 negative-policy scenarios for Rosa and Golpeceri are
> retained for traceability only. Current validation must confirm that V12 removes both units
> from catalog results and that the assistant does not offer either unit as reservable.

## Prerequisites

* Java 25 and Maven Wrapper available.
* PostgreSQL configured through the existing `DATABASE_URL`, `DATABASE_USERNAME` and
  `DATABASE_PASSWORD` variables.
* `BOOKING_MCP_ENABLED=false` and `MISTERPLAN_MCP_ENABLED=false`.
* No real credentials or secrets committed to the repository.

## Build and tests

From the repository root:

```powershell
.\mvnw.cmd test
```

The focused implementation checks should include:

```powershell
.\mvnw.cmd "-Dtest=*PropertyCatalog*,*BookingChannel*,*Chat*" test
```

Expected result: all existing tests and the new catalog/channel tests pass; no provider
network call is required for static policy cases.

Verified locally: `.\mvnw.cmd test` completed successfully with 211 tests, 0 failures,
0 errors and 0 skipped tests.

## Database verification

Start the existing PostgreSQL service, run the application or Flyway test profile, and verify
that migrations reach V9 without checksum repair. Confirm that:

1. V5 through V8 checksums remain unchanged.
2. `configuracion_habitacion` contains the approved Azul, Verde, Amarilla, Roja and Ducha
   configurations; Rosa and Hidro may have valid empty configuration lists.
3. Ducha has a `CATALOG` double row and a `MISTER_PLAN` triple/extra-bed row.
4. Rosa and Golpeceri have explicit negative policies for all reservation channels.
5. Hidro has a negative Booking policy and a positive direct-contact policy.
6. Existing seasonal rates and static availability flags remain intact.

## End-to-end scenarios

Run the API with the local profile:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"
```

Check health:

```powershell
curl.exe http://localhost:8080/actuator/health
```

Send `POST http://localhost:8080/api/v1/chat` requests using the contract examples and ask:

* `¿Cómo es la Azul?`
* `¿La Verde puede ser individual?`
* `¿Se puede reservar la Ducha para tres por Mister Plan?`
* `¿Puedo reservar la Hidro por Booking?`
* `¿Cómo reservo la Rosa?`
* `¿Está disponible Golpeceri del 10 al 12 de agosto?`

Expected outcomes:

* Static configuration answers cite the property catalog.
* Booking eligibility is described without claiming a free date.
* Hidro is routed only to configured direct contacts.
* Rosa and Golpeceri receive no reservation route.
* Date-specific questions state the live limitation while both providers are disabled.
* Ducha preserves the triple representation without confirming a reservation.

## Optional redirection checks

Set one approved Booking destination and host allow-list in the environment and repeat a
Booking-eligible room question. The response MUST include that configured destination. If no
valid destination is configured, the response MUST use the configured contact fallback.
Repeat the same request for Hidro, Rosa and Golpeceri; none may include the Booking destination.

## Validation record

With PostgreSQL 17 running locally and both live providers disabled, the health endpoint
returned HTTP 200 with `liveness=UP` and `readiness=UP`. The six contract scenarios above
were exercised without credentials:

* Azul: double with one 1.50 m bed or individual.
* Verde: double with two 0.90 m beds or individual.
* Ducha: Booking-eligible; Mister Plan triple wording preserved without confirmation.
* Hidro: direct-contact route only.
* Rosa and Golpeceri: no reservation route.
