# Feature Specification: Hotel Booking Channel Rules

> **Historical specification:** This feature describes the pre-V12 catalog. Flyway V12
> supersedes its Rosa and Golpeceri reservation outcomes by retiring both units from the
> active catalog. Use the current catalog and V12 behavior for implementation and validation.

**Feature Branch**: `003-hotel-booking-channel-rules`

**Created**: 2026-12-23

**Status**: Draft

**Input**: User description: "Define the hotel's room configurations and reservation channels. Azul, Verde, Amarilla,
Roja, and Ducha can be reserved through Booking. Rosa cannot be reserved through Booking or any other channel. Golpeceri
cannot be reserved through Booking or any other channel. Azul can be double with a 1.50 m bed or individual. Verde can
be double with two 0.90 m beds or individual. Amarilla and Roja are doubles with a 1.50 m bed. Ducha is a double with
two 1.20 m beds and can also be represented in Mister Plan as a double plus an extra bed for three guests. Hidro cannot
be reserved through Booking and must use phone, WhatsApp, email, or another configured contact channel. Booking's Demand
API is unavailable, and both Booking and Mister Plan live integrations remain disabled."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Understand room configurations (Priority: P1)

As a guest, I want accurate information about each hotel room's bed configuration and occupancy modes so that I can
choose an appropriate room without receiving invented details.

**Why this priority**: Correct room information is the core value of the hotel catalog and prevents incorrect
reservation expectations.

**Independent Test**: Ask the assistant about each named room and verify that the response contains only the approved
configuration for that room and identifies any configuration that is not specified.

**Acceptance Scenarios**:

1. **Given** the guest asks about Azul, **When** the assistant answers, **Then** it identifies the room as either a
   double with one 1.50 m bed or an individual room.
2. **Given** the guest asks about Verde, **When** the assistant answers, **Then** it identifies the room as either a
   double with two 0.90 m beds or an individual room.
3. **Given** the guest asks about Amarilla or Roja, **When** the assistant answers, **Then** it identifies the room as a
   double with one 1.50 m bed.
4. **Given** the guest asks about Ducha, **When** the assistant answers, **Then** it identifies the room as a double
   with two 1.20 m beds.
5. **Given** the guest asks about a room whose bed configuration is not specified in this feature, **When** the
   assistant answers, **Then** it uses only the approved catalog information and does not invent a bed type or size.

### User Story 2 - Explain reservation channels accurately (Priority: P1)

As a guest, I want to know whether a room can be reserved through Booking, direct contact, or no channel so that I am
not sent to an invalid reservation path.

**Why this priority**: Channel eligibility determines whether the guest can use Booking or must contact the
accommodation directly.

**Independent Test**: Ask how to reserve each hotel room and verify that only Azul, Verde, Amarilla, Roja, and Ducha are
eligible for Booking guidance; Hidro uses direct contact and Rosa has no reservation channel.

**Acceptance Scenarios**:

1. **Given** the guest asks to reserve Hidro through Booking, **When** the assistant answers, **Then** it explains that
   Hidro is not available through Booking and offers the configured phone, WhatsApp, email, or other direct-contact
   options.
2. **Given** the guest asks to reserve Azul, Verde, Amarilla, Roja, or Ducha through Booking, **When** the assistant
   answers, **Then** it explains that the room is eligible for the Booking route without claiming that a requested date
   is available.
3. **Given** the guest asks to reserve Rosa, **When** the assistant answers, **Then** it explains that Rosa cannot be
   reserved through Booking or any other channel and does not offer a reservation path.
4. **Given** the guest asks generally which hotel rooms can use Booking, **When** the assistant answers, **Then** it
   lists only Azul, Verde, Amarilla, Roja, and Ducha.

### User Story 3 - Handle unavailable live providers honestly (Priority: P1)

As a guest, I want honest guidance when live Booking or Mister Plan availability cannot be checked so that the assistant
does not present an unconfirmed reservation as available.

**Why this priority**: Booking has not granted access to the Demand API and Mister Plan is not responding, so the
assistant must not simulate either provider.

**Independent Test**: Submit complete date-based availability questions while both live providers are unavailable and
verify that the assistant gives a clear limitation and a configured reservation path instead of a confirmed result.

**Acceptance Scenarios**:

1. **Given** both live providers are unavailable, **When** the guest asks for availability on specific dates, **Then**
   the assistant states that it cannot confirm live availability and provides the configured contact fallback or an
   approved Booking deep link/widget when available.
2. **Given** the guest asks to reserve Ducha for three people through Mister Plan, **When** Mister Plan is unavailable,
   **Then** the assistant preserves the configured Ducha representation as a double plus an extra bed for three guests
   but does not claim that the reservation is confirmed.
3. **Given** the guest asks for Booking availability for Hidro, **When** the assistant answers, **Then** it does not
   offer Hidro as a Booking result and routes the guest to direct contact.
4. **Given** the guest asks for availability or a reservation for Rosa, **When** the assistant answers, **Then** it
   explains that Rosa is not reservable through any channel and does not claim availability.
5. **Given** the guest asks for availability or a reservation for Golpeceri, **When** the assistant answers, **Then** it
   explains that Golpeceri is not reservable through any channel and does not claim availability.

### Edge Cases

- A request for a room by an unknown nickname or spelling variation must be clarified rather than mapped to a different
  room.
- A guest may ask for a room configuration that is not compatible with the room's approved profile; the assistant must
  explain the supported configurations without inventing another one.
- A date-specific request must remain distinct from static channel eligibility: a Booking-eligible room is not
  automatically available for the requested dates.
- A request for Rosa or Golpeceri must never be converted into a Booking link, direct-contact reservation, or confirmed
  availability.
- If no phone, WhatsApp, email, deep link, or widget is configured, the assistant must use the existing generic contact
  fallback.
- If a provider is enabled in a future environment but returns an unsupported or ambiguous result, the assistant must
  not convert it into confirmed availability.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The assistant MUST maintain an approved hotel-room profile for Azul, Verde, Amarilla, Roja, Rosa, Ducha,
  and Hidro.
- **FR-001a**: An approved room profile MAY exist without a bed configuration, for example Rosa or Hidro when no
  bed detail is approved. Such a profile remains valid for channel and reservation guidance, and the assistant MUST
  not invent a bed type or size for it.
- **FR-002**: The Azul profile MUST allow the descriptions "double with one 1.50 m bed" and "individual".
- **FR-003**: The Verde profile MUST allow the descriptions "double with two 0.90 m beds" and "individual".
- **FR-004**: The Amarilla and Roja profiles MUST describe each room as a double with one 1.50 m bed.
- **FR-005**: The Ducha profile MUST describe the room as a double with two 1.20 m beds.
- **FR-006**: The Ducha profile MUST support the Mister Plan representation "double plus one extra bed" for three guests
  when that provider is available.
- **FR-007**: The hotel channel policy MUST mark only Azul, Verde, Amarilla, Roja, and Ducha as eligible for Booking
  reservation guidance.
- **FR-008**: The hotel channel policy MUST mark Hidro as ineligible for Booking and route direct-reservation requests
  to configured phone, WhatsApp, or email channels.
- **FR-009**: The hotel channel policy MUST mark Rosa as not reservable through Booking or any other reservation
  channel.
- **FR-010**: The apartment channel policy MUST mark Golpeceri as not reservable through Booking or any other
  reservation channel.
- **FR-011**: The assistant MUST distinguish channel eligibility from date-specific availability and MUST NOT treat
  either as proof that a requested stay is available.
- **FR-012**: While live Booking and Mister Plan sources are unavailable, the assistant MUST NOT call or simulate either
  source and MUST clearly state the limitation for date-specific availability requests.
- **FR-013**: For Booking-eligible rooms, the assistant MUST offer an approved Booking deep link or search widget when
  configured; otherwise it MUST use the configured contact fallback.
- **FR-014**: The assistant MUST identify static room information as accommodation catalog information.
- **FR-015**: The room and channel profiles MUST be persisted and updated while preserving existing catalog data and
  previously recorded room policies.
- **FR-016**: The assistant MUST not invent a bed configuration for Rosa or any other room whose approved profile does
  not contain that detail.
- **FR-017**: The assistant MUST not offer a reservation path or claim availability for Rosa or Golpeceri.

### Key Entities

- **Hotel room profile**: The approved room name, bed configurations, supported occupancy modes, and any
  provider-specific representation.
- **Reservation channel policy**: Whether a room may be routed to Booking, direct contact, or a provider-specific
  workflow.
- **Live availability source state**: Whether a provider can currently return a trustworthy date-specific result.
- **Contact and redirection options**: Configured phone, WhatsApp, email, Booking deep link, or search widget
  destinations.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of acceptance tests for Azul, Verde, Amarilla, Roja, and Ducha return the approved bed configurations
  without adding unsupported sizes or occupancy modes.
- **SC-002**: 100% of hotel-room channel tests route Hidro to direct contact, Rosa to no reservation path, and only
  Azul, Verde, Amarilla, Roja, and Ducha to Booking guidance.
- **SC-003**: 0 date-specific responses claim confirmed availability while Booking and Mister Plan live sources are
  unavailable.
- **SC-004**: 100% of Ducha tests that request three guests preserve the "double plus extra bed" representation without
  claiming a confirmed reservation when Mister Plan is unavailable.
- **SC-005**: For every reservation request on a reservable room, a guest can obtain a concrete next step: an approved
  Booking destination, a configured direct-contact channel, or the existing generic fallback. For rooms that cannot be
  reserved through any channel (Rosa, Golpeceri), the assistant must clearly state that no reservation path exists and
  must not offer any destination or availability claim.

## Assumptions

- Rosa is not reservable through Booking or any other channel, and its static catalog information remains available
  without inventing a bed configuration.
- Golpeceri is not reservable through Booking or any other channel.
- Static room/channel information is catalog data and is not a substitute for date-specific occupancy.
- Booking Demand API access will not be used for this feature; Booking guidance is limited to approved deep links or
  widgets when configured.
- Mister Plan remains disabled until a trustworthy operational response is available; its Ducha mapping is documented
  for future provider use.
- Existing contact configuration is authoritative for phone, WhatsApp, email, and generic fallback wording.
- Direct contact channels for this feature are limited to the existing configured phone, WhatsApp number and email
  address.
- Rosa and Hidro may have approved profiles without bed configurations; those profiles remain valid for channel and
  reservation guidance without invented bed details.
- Existing environments must retain prior catalog data and room policies when the feature is introduced.

