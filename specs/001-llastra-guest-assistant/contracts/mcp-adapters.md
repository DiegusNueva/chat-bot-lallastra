# MCP Adapter Contract

This contract describes the application boundary, not a vendor's concrete MCP tool schema.
Mister Plan, official Booking, and optional Apify endpoints and credentials are supplied by
environment-backed configuration. `BOOKING_MCP_URL` may use the public official default
`https://demandapi-mcp.booking.com` and remains overrideable. Runtime MCP tool names and
schemas are discovered from each configured server and are not committed as static definitions.

## Read-only capability

The application may invoke only runtime-discovered capabilities that map to read-only
availability lookups:

- **Mister Plan**: Primary availability and operational source.
- **Official Booking MCP**: Main Booking integration.
- **Apify**: Optional third-party Booking connector behind an independent adapter implementing
  the same availability port. `BOOKING_PROVIDER` selects `OFFICIAL`, `APIFY`, or `BOTH`.

No create, update, cancel, payment, or other mutation tool may be exposed to the agent or
application use case. The agent/application never chooses tool names from guest text. At
runtime, the adapter must discover tools using `tools/list`, map only compatible read-only
availability capabilities, and reject mutation or unknown capabilities. A tool-list hint or
schema that cannot be safely mapped is not permission to invoke it.

## Availability request

The outbound port maps a validated application query to a compatible schema discovered at
runtime. Vendor schemas are not hardcoded. The logical request contains:

| Field | Required | Rule |
|---|---:|---|
| `checkIn` | Yes | ISO calendar date; before `checkOut` |
| `checkOut` | Yes | ISO calendar date; after `checkIn` |
| `adults` | Yes | Positive and within configured maximum |
| `childrenAges` | Conditional | Include when required by the discovered capability |
| `accommodationType` | Yes | `hotel-rural` or `apartamentos` |

No tool call occurs while a required field is missing. In that case the assistant asks the
guest for the missing information.

## Normalized response

The outbound adapter returns the source identity, a confirmed/unknown availability state,
available unit names when returned by the tool, check timestamp, and whether confirmation is
still required. An empty, malformed, contradictory, failed, or timed-out result is not
availability confirmation.

Mister Plan takes precedence when its result conflicts with official Booking or Apify. Emit a
structured, privacy-safe internal discrepancy event; do not present confusing conflicting
results to the guest. If Mister Plan fails, does not respond, or times out, do not present
Booking or Apify availability as confirmed; return the configured contact fallback with
`grounded=false` and `fallback=true`. A retry may be suggested only in addition to the fallback.

## Transport and failure behavior

- Use Streamable-HTTP, with one named connection per configured MCP server.
- Configure Mister Plan with `MISTERPLAN_MCP_URL`, `MISTERPLAN_MCP_TOKEN`, and
  `MISTERPLAN_MCP_ENABLED`; default it off in local/test when its token is absent.
- Configure official Booking with `BOOKING_MCP_URL`, `BOOKING_API_KEY`, and
  `BOOKING_AFFILIATE_ID` and `BOOKING_MCP_ENABLED`; `BOOKING_MCP_URL` defaults to the safe
  official endpoint, while local/test runs without credentials keep the integration disabled.
  `BOOKING_PROVIDER` selects `OFFICIAL`, `APIFY`, or `BOTH` and defaults to `OFFICIAL`.
  Configure Apify with `APIFY_API_TOKEN`, `APIFY_BOOKING_ACTOR_ID`, `APIFY_ENABLED=false`,
  and optional `APIFY_BOOKING_BASE_URL`.
- Keep credentials, tokens, API keys, and provider tool schemas out of source, prompts, tests,
  and versioned configuration. The public official Booking MCP endpoint above is the only
  permitted endpoint default; configure all other endpoints externally. Use `${VAR:}`
  placeholders for runtime values in examples and never document secrets.
- Apply 2-second connect, 5-second MCP/Apify read, and 20-second total chat deadlines; cancel
  expired calls. Map connection, protocol, timeout, missing-credential, disabled-source, and
  schema-mismatch failures to a controlled fallback.
- Offer fallback contacts in phone, WhatsApp, email order; never claim availability from an
  unavailable or incompatible source.
- Never send user-controlled URLs, tool names, credentials, or arbitrary tool arguments.
- Return only guest-safe source labels; do not expose MCP endpoint URLs, raw payloads, or
  internal error messages.
- Confirm each vendor server's shared-session behavior and service-account access policy.
