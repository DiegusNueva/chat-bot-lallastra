# Chat Behavior Contract: Hotel Booking Channel Rules

> **Historical contract:** V12 supersedes the Rosa and Golpeceri rows below. They are retired
> from the active catalog, so current responses must clarify that those units are unknown or
> unavailable in the current catalog without exposing historical reservation policies.

## Public endpoint

The existing `POST /api/v1/chat` endpoint remains the only public interface. The request and
response JSON shapes do not change. Static rule answers are returned through the existing
`sources` array with `type: "property-catalog"`.

## Required behavior

| User intent | Required result |
|---|---|
| Ask for Azul configuration | State double with one 1.50 m bed or individual |
| Ask for Verde configuration | State double with two 0.90 m beds or individual |
| Ask for Amarilla or Roja | State double with one 1.50 m bed |
| Ask for Ducha | State double with two 1.20 m beds |
| Ask for Ducha for three through Mister Plan | Preserve double plus extra bed representation; do not confirm booking while Mister Plan is disabled |
| Ask to reserve Azul, Verde, Amarilla, Roja or Ducha | Explain Booking eligibility and MUST include a valid configured Booking destination when one exists; otherwise use the configured contact fallback; do not claim date availability |
| Ask to reserve Hidro through Booking | Reject Booking and provide configured direct-contact options |
| Ask to reserve Rosa | State that no reservation channel exists; provide neither link nor contact route |
| Ask to reserve Golpeceri | State that no reservation channel exists; provide neither link nor contact route |
| Ask for dates while both live providers are disabled | State that live availability cannot be confirmed and use approved fallback guidance |

## Safety and source semantics

1. `PROPERTY_CATALOG` identifies static room, bed and channel facts.
2. A Booking-eligible policy is not a positive date-availability result.
3. `BOOKING_MCP_ENABLED=false` and `MISTERPLAN_MCP_ENABLED=false` prevent calls to those
   providers for this feature.
4. Rosa and Golpeceri are terminal no-route outcomes; no Booking deep link, widget, direct
   contact or confirmed availability may be appended.
5. Hidro MUST use configured direct contacts when requested, but never a Booking destination.
6. When no direct contact or approved Booking destination is configured, the existing generic
   contact fallback remains the response path.
7. When a valid approved Booking deep link or widget is configured for a Booking-eligible room,
   the response MUST include it. Deep links take priority over widgets.

## Request examples

The existing request shape is used:

```json
{
  "sessionId": "00000000-0000-0000-0000-000000000001",
  "message": "¿Se puede reservar la Hidro por Booking?",
  "accommodation": "hotel-rural",
  "checkIn": null,
  "checkOut": null,
  "adults": null,
  "childrenAges": []
}
```

The response must preserve the existing `answer`, `sources`, `grounded`, `fallback`,
`confirmationRequired` and `privacyNotice` fields. Exact prose is localized and belongs to
the application tests; the invariant is the reservation route and source semantics above.
