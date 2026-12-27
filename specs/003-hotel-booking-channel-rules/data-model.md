# Data Model: Hotel Booking Channel Rules

> **Historical data model:** Flyway V12 supersedes the Rosa and Golpeceri rows described here
> by removing those units and their dependent rates, configurations and channel policies from
> the active catalog.

## Existing tables preserved

The feature reads, but does not alter, the existing `alojamiento`, `habitacion`,
`apartamento`, `precio_habitacion` and `precio_apartamento` tables. V5 through V8 remain
immutable. `habitacion.disponible` and `apartamento.disponible` are static catalog flags and
are not date-specific inventory.

## `configuracion_habitacion`

One row represents one approved occupancy/bed configuration for a room.

| Column | Type | Rules |
|---|---|---|
| `id` | `BIGINT` identity | Primary key |
| `habitacion_id` | `INTEGER` | Required FK to `habitacion(id)` |
| `contexto` | `VARCHAR(20)` | `CATALOG` or `MISTER_PLAN` |
| `modalidad` | `VARCHAR(20)` | `INDIVIDUAL`, `DOBLE` or `TRIPLE` |
| `numero_camas` | `SMALLINT` | Positive when supplied |
| `ancho_cama_cm` | `SMALLINT` nullable | Positive centimetres; nullable when not specified |
| `capacidad` | `SMALLINT` | Positive guest capacity |
| `cama_supletoria` | `BOOLEAN` | Whether the representation includes an extra bed |
| `orden` | `SMALLINT` | Stable display order |

The uniqueness key is the room, context and configuration values. The adapter orders by
`habitacion_id`, `contexto`, and `orden`.

Approved seed rows:

* Azul: catalog double, one 150 cm bed; catalog individual with no invented bed dimension.
* Verde: catalog double, two 90 cm beds; catalog individual with no invented bed dimension.
* Amarilla: catalog double, one 150 cm bed.
* Roja: catalog double, one 150 cm bed.
* Ducha: catalog double, two 120 cm beds; Mister Plan triple representation with the same
  two beds plus one extra bed.
* Rosa and Hidro: no bed configuration is added by this feature because the source
  requirements do not specify one.

## `politica_canal_habitacion`

One row represents the explicit reservation outcome for one hotel room and one channel.

| Column | Type | Rules |
|---|---|---|
| `habitacion_id` | `INTEGER` | Required FK to `habitacion(id)` |
| `canal` | `VARCHAR(20)` | `BOOKING`, `MISTER_PLAN` or `DIRECT` |
| `reservable` | `BOOLEAN` | Eligibility only, never date availability |
| `motivo` | `VARCHAR(255)` nullable | Stable explanation for a negative policy |

Primary key: `(habitacion_id, canal)`.

Seeded outcomes:

| Room | Booking | Mister Plan | Direct |
|---|---:|---:|---:|
| Azul | yes | not specified | not specified |
| Verde | yes | not specified | not specified |
| Amarilla | yes | not specified | not specified |
| Roja | yes | not specified | not specified |
| Ducha | yes | yes | not specified |
| Hidro | no | not specified | yes |
| Rosa | no | no | no |

“Not specified” means no policy row is created; it is not converted into a positive
reservation route.

## `politica_canal_apartamento`

This table has the same columns and constraints as the room policy table, with
`apartamento_id` as its foreign key and primary-key component.

Seeded outcome:

| Apartment | Booking | Mister Plan | Direct |
|---|---:|---:|---:|
| Golpeceri | no | no | no |

Other apartments retain their existing catalog data and receive no new channel claim.

## Domain mapping

* `RoomConfiguration` contains the context, occupancy mode, bed count, optional bed width,
  capacity and extra-bed flag.
* `ReservationChannel` is a closed enum for `BOOKING`, `MISTER_PLAN` and `DIRECT`.
* `ReservationChannelPolicy` contains the channel, eligibility and optional reason.
* `CatalogRoom` exposes immutable lists of configurations and policies in addition to its
  existing name, static availability, type, extra-bed and seasonal-rate fields.
* `CatalogApartment` exposes immutable channel policies in addition to its existing fields.

All records validate positive identifiers/capacities, nonblank names, nonnegative dimensions
when present, and defensive-copy their lists. No Spring, JDBC or HTTP type enters the domain.

An approved room profile may have an empty configuration list. This is valid for Rosa and
Hidro because their reservation policies are known but no bed detail has been approved by
this feature; the assistant must not invent a bed type or size for such a profile.

## Booking redirection contract

`BookingRedirectionRequest` contains the resolved Booking-eligible room name and guest
language. `BookingRedirectionPort.resolve(request)` has no network side effects and returns a
`BookingDestination` with:

| Field | Allowed values |
|---|---|
| `kind` | `DEEP_LINK`, `WIDGET`, `NONE` |
| `url` | Absolute `https://` URL when `kind` is not `NONE`; otherwise null |
| `reason` | `CONFIGURED`, `MISSING`, or `INVALID_URL` |

Resolution priority is deep link before widget. Only absolute HTTPS URLs whose host is in the
externally configured allow-list are valid. Relative paths, `http://`, `javascript:`, `data:`
and non-allow-listed hosts are rejected. Missing or invalid values return `NONE` and never
throw. The configured properties are:

* `ASSISTANT_INTEGRATIONS_BOOKING_DEEP_LINK`
* `ASSISTANT_INTEGRATIONS_BOOKING_SEARCH_WIDGET_URL`
* `ASSISTANT_INTEGRATIONS_BOOKING_ALLOWED_HOSTS`

## Reservation policy contract

`ReservationPolicyUseCase.evaluate(ReservationPolicyRequest)` returns empty when the message
is not a reservation or availability request. Otherwise `ReservationPolicyRequest` contains
the raw length-validated guest message, optional session ID, optional explicit accommodation
and optional current conversation context. The result is `ReservationPolicyResult` with:

* `outcome`: `BOOKING_ELIGIBLE`, `DIRECT_CONTACT`, `NOT_RESERVABLE`,
  `ACCOMMODATION_ONLY`, or `NEEDS_CLARIFICATION`;
* resolved room name when applicable;
* a `BookingDestination` when Booking guidance applies; and
* short reason codes for observability.

Known names are Azul, Verde, Amarilla, Roja, Rosa, Ducha, Hidro and Golpeceri, plus only
explicitly approved aliases. A conflicting accommodation requires clarification before
context changes. No named room plus no accommodation produces accommodation-level guidance,
not a guessed room. The result never asserts date-specific availability and has no
persistence or network side effects.

## Configuration data outside PostgreSQL

Booking redirection remains environment configuration, not catalog data:

* `ASSISTANT_INTEGRATIONS_BOOKING_DEEP_LINK`
* `ASSISTANT_INTEGRATIONS_BOOKING_SEARCH_WIDGET_URL`
* `ASSISTANT_INTEGRATIONS_BOOKING_ALLOWED_HOSTS`

The adapter/port returns only configured approved destinations. No destination is generated
from a guest message, room nickname or arbitrary URL.
