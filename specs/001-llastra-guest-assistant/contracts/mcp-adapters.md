# MCP Adapter Contract

This contract describes the application boundary, not the vendor's concrete MCP tool schema.
Mister Plan and Booking server URLs, authentication, tool names, and request/response shapes
must be verified against their configured MCP servers before production is enabled.

## Read-only capability

The application may invoke only configured read-only lookup tools:

- **Mister Plan**: Primary availability and operational source.
- **Booking**: Supplemental availability/information source where configured.

No create, update, cancel, payment, or other mutation tool may be exposed to the agent or
application use case. Tool names are configuration-controlled and are never selected from
guest text.

## Availability request

The outbound port maps a validated application query to the vendor's configured tool schema.
The logical request contains:

| Field | Required | Rule |
|---|---:|---|
| Accommodation | Yes | Hotel Rural or Apartamentos |
| Check-in date | Yes | ISO calendar date; before check-out |
| Check-out date | Yes | ISO calendar date; after check-in |
| Guest count | Yes | Positive and within configured maximum |
| Guest ages | Conditional | Request only when the vendor tool requires ages |

No tool call occurs while a required field is missing. In that case the assistant asks the
guest for the missing information.

## Normalized response

The outbound adapter returns the source identity, a confirmed/unknown availability state,
available unit names when returned by the tool, check timestamp, and whether confirmation is
still required. An empty, malformed, contradictory, failed, or timed-out result is not
availability confirmation.

Mister Plan takes precedence when its result conflicts with Booking. Emit a structured,
privacy-safe internal discrepancy event; do not present confusing conflicting results to the
guest. If Mister Plan fails, use Booking only as a clearly attributed supplemental result
when its returned information is sufficient, otherwise use the configured contact fallback.

## Transport and failure behavior

- Use Streamable-HTTP, with one named connection per configured server.
- Keep endpoint URLs, credentials, and timeout settings outside versioned source and prompts.
- Apply a bounded request timeout and map connection, protocol, timeout, and invalid-result
  failures to typed application errors.
- Never send user-controlled URLs, tool names, credentials, or arbitrary tool arguments.
- Return only guest-safe source labels; do not expose MCP endpoint URLs, raw payloads, or
  internal error messages.
- Confirm each vendor server's shared-session behavior and service-account access policy.
