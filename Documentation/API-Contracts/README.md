# Session 4 API contracts

The six final modules are listed in the [root README](../../README.md). Business APIs are planned. Today the skeletons expose GET /actuator/health. The [data model](../DATA-MODEL.md) defines field types, enums, relationships and rules.

## Shared rules

- Gateway routes /api/v1/** to each owner. Public APIs require Keycloak bearer tokens. Validate issuer, signature, audience and expiration. Missing/invalid credentials return 401. Insufficient farm permission returns 403. An inactive MS1 profile is denied.
- OWNER and MANAGER manage operations, ADVISOR maintains permitted agronomy and reads reports, and WORKER completes assigned tasks. MS1 owns farm permission. Keycloak owns credentials and realm roles such as FARMER and catalogue administrator.
- /internal/v1/** requires service credentials and is excluded from public routing. Resolve authoritative farm scope before checking permission. Structural scope endpoints avoid recursive permission calls.
- Application IDs are UUIDs and Keycloak IDs are opaque Strings. Use LocalDate ISO dates and UTC Instant timestamps. Reporting date ranges include both endpoint dates in the farm reporting time zone supplied in report configuration. Instant intervals are half-open [start,end).
- BigDecimal JSON fields are decimal numbers. Units are hectares, cm, mm, m³, m³/hour, m/s, kW, MJ/m²/day, volumetric percent and TND. Total TND costs use three fractional digits. Temperature, coordinates and signed variances may be negative.
- GET request fields are query parameters unless in the URI. Writes use JSON. Paths are authoritative for scoped IDs. Response entity definitions are in DATA-MODEL.md, with sensitive exclusions in each contract.
- Errors use Problem Details with status, title, detail and traceId. Use 400 for malformed values, 404 for missing resources, 409 for conflicts, 410 for expired invitations, 422 for missing agronomic inputs or failed constraints, and 503 for unavailable/stale dependencies. Resource creation returns Location.
- Proposed connect timeout is 500 ms and read timeout 1.5 s within an overall deadline. Retry safe reads at most once. Do not hold a local write transaction while waiting for remote calls.
- Draft names now follow the detailed design, including plantingSeasonId, plannedVolumeM3, measuredVolumeM3 and executionStatus. The earlier brief fields are superseded in this design. Business endpoints are unimplemented.

## Inter-service inventory

| Caller → provider | Exchange | Why this transport | Unavailable |
| --- | --- | --- | --- |
| MS2–MS6 → MS1 | subject, farmId, permission, optional taskId → allowed and resolved local userId | OpenFeign REST needs current authorization | 503, fail closed |
| MS1 → MS2 | farmId → farm scope | REST validates membership target | 503 or 404, no membership write |
| MS1 → MS5 | taskId → farmId, executionStatus | REST validates assignment scope | 503 or 404, no assignment |
| MS3/MS4/MS6 → MS2 | fieldId → farmId, coordinates | REST resolves current scope or validates a field budget target | 503 or 404 |
| MS5 → MS2 | fieldId → area, source availability and equipment | REST needs current physical context | 503 or missing-data 422 |
| MS5 → MS3 | fieldId, date → plantingSeasonId, stage, Kc and soil | REST needs dated agronomy | 503 or missing-input 422 |
| MS5 → MS4 | coordinates, window → forecast IDs, interval ET/rain, freshness and quality | REST needs fresh inputs | 503 for stale/unavailable coverage |
| MS4 → provider | coordinates, period → observations, forecasts, alerts | External REST adapter normalizes data | Valid cache or 503 |
| MS2 → MS1 | FarmRegistered.v1 | RabbitMQ decouples owner provisioning | Outbox retry, access waits |
| MS5 → MS6 | WaterConsumptionRecorded.v1 | RabbitMQ decouples completion from analytics | Retry and duplicate-safe processing |

Private databases have no cross-service JPA associations or database foreign keys. MS6 budgets are advisory, outside MS5 hard scheduling constraints.
