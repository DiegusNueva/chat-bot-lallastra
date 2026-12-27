# Data Model: Guest Information v2

## InformationVersion

Represents the curated guest-information release that is active or historically published.

| Field | Type | Rules |
|---|---|---|
| `id` | `BIGINT` | Primary key. |
| `version` | `VARCHAR` | Required, unique semantic version such as `2.0.0`. |
| `status` | `VARCHAR` | Required; only supported catalog states are allowed, with one current `PUBLISHED` version. |
| `published_at` | timestamp | Required when the version is published. |

The application selects the current published version for guest-information queries. A new version is inserted rather than rewriting facts from a previously published version.

## AccommodationFact

Represents a policy, schedule, service, transport or operational statement.

| Field | Type | Rules |
|---|---|---|
| `id` | `BIGINT` | Primary key. |
| `information_version_id` | `BIGINT` | Required foreign key to `InformationVersion`. |
| `fact_key` | `VARCHAR` | Required stable identifier, unique within a version. |
| `category` | `VARCHAR` | Required; `POLICY`, `SCHEDULE`, `SERVICE`, `TRANSPORT` or `ATTRACTION`. |
| `accommodation_scope` | `VARCHAR` | Required; `HOTEL`, `APARTMENTS` or `BOTH`. |
| `title_es`, `title_en` | `VARCHAR` | Required localized labels. |
| `content_es`, `content_en` | `TEXT` | Required localized fact content. |
| `sort_order` | integer | Required non-negative presentation order. |

Examples include minimum stay, pet eligibility, cancellation, check-in/check-out, breakfast, key pickup, late arrival, fiber internet, parking, transport and proximity to Los Bufones de Pría.

## NearbyRecommendation

Represents a named nearby restaurant, beach or attraction associated with an accommodation.

| Field | Type | Rules |
|---|---|---|
| `id` | `BIGINT` | Primary key. |
| `information_version_id` | `BIGINT` | Required foreign key to `InformationVersion`. |
| `recommendation_key` | `VARCHAR` | Required stable identifier, unique within a version. |
| `accommodation_scope` | `VARCHAR` | Required; `HOTEL` or `APARTMENTS`. |
| `kind` | `VARCHAR` | Required; `RESTAURANT`, `BEACH` or `ATTRACTION`. |
| `name` | `VARCHAR` | Required display name. |
| `description_es`, `description_en` | `TEXT` | Required localized context. |
| `walking_minutes` | integer | Optional non-negative approximate walking time. |
| `recommendation_label` | `VARCHAR` | Optional; `HOTEL_RECOMMENDATION` or `SPECIAL_RECOMMENDATION`. |
| `location_context` | `VARCHAR` | Optional place context such as `La Pesa` or `Garaña de Pría`. |
| `sort_order` | integer | Required non-negative presentation order. |

Recommendations are always scoped to the lodging whose surroundings they describe. Exact distances are not stored unless supplied; the hotel restaurant list may store the supplied approximate eight-minute walking time.

## Relationships

```text
InformationVersion 1 ──── * AccommodationFact
InformationVersion 1 ──── * NearbyRecommendation
```

The existing accommodation identifiers remain the source of truth for hotel and apartment names. Guest-information rows use a constrained scope value rather than duplicating accommodation records.

## Validation and invariants

- Every published fact has both Spanish and English content.
- A fact or recommendation cannot be active without an information version.
- Only one published information version is selected as current.
- Numeric constraints are represented exactly in seeded content and covered by tests: four nights, less than seven kilograms, 15:00, 17:00, 12:00 and 20:00.
- The hotel pet policy and apartment pet policy are separate rows and cannot be merged by retrieval.
- Recommendations for the hotel and apartments are separate rows; a restaurant or beach cannot appear under the wrong accommodation.
- A late hotel arrival is an instruction to contact the establishment, not a guaranteed service.
- No price, season, availability or booking-policy row is updated by the guest-information migration.
- Missing scope or missing catalog rows result in clarification or safe fallback, not a fabricated fact.
