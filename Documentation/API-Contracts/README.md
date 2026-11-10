# Draft API contracts

These interfaces are for review. The running skeletons expose `GET /actuator/health` only. During implementation, publish versioned OpenAPI specifications and Swagger UI in the development environment.

## Shared rules

- Gateway accepts public `/api/v1/**` routes. Every public endpoint requires a Keycloak bearer token. Return 401 for invalid or missing credentials and 403 for authenticated subjects without the required farm permission. Workers may update only assigned tasks. Return 404 for missing resources within an authorized scope.
- Internal `/internal/v1/**` routes require audience-scoped service credentials and are excluded from public routing. The service performing an operation resolves farm scope before checking membership and never accepts a caller-provided farm ID as proof of authorization.
- IDs are UUIDs except Keycloak subjects, which are opaque strings. Use ISO 8601 dates and UTC instants, WGS 84 coordinates, hectares, millimetres, cubic metres and TND. Decimal quantities are nonnegative unless explicitly signed, as for actual minus planned variance.
- For GET, request fields are query parameters unless named in the path. For writes, use JSON and the documented header where applicable. Error bodies follow Problem Details with `status`, `title`, `detail` and `traceId`. A 422 means the schedule or estimate cannot satisfy business constraints. A 503 indicates an unavailable or stale dependency. Supply a Location header on resource creation.
- Proposal for a prototype: 500 ms connect timeout and 1.5 s read timeout per call. Retry only safe reads once within the total request deadline. Fail closed for authorization. Never hold a database transaction while waiting for a remote service.

## Interaction inventory

| Caller → provider | Exchange | Why this transport | Unavailable |
| --- | --- | --- | --- |
| MS1, MS2, MS3, MS4, MS5 → Common | Subject, farm, permission and optional task → authorization decision | OpenFeign REST for current access decision | 503, no protected operation |
| Common → MS1 | Farm scope for membership changes | OpenFeign REST validates current resource | 503, no membership write |
| Common → MS4 | Task scope before assignment | OpenFeign REST prevents cross-farm assignment | 503, no assignment |
| MS2, MS3, MS4 → MS1 | Field scope, coordinates and any relevant resource constraints | OpenFeign REST for current authoritative field data | 503, no dependent operation |
| MS4 → MS2 | Active crop, stage, coefficient and soil profile | OpenFeign REST for date-specific inputs | 503 on unavailable service, 422 if required data is absent |
| MS4 → MS3 | Location and time window → timestamped forecast | OpenFeign REST for fresh weather | 503 on unavailable or stale forecast |
| MS3 → forecast provider | Coordinates/time → forecast and observations | Provider REST adapter keeps vendor details out of MS4 | Use a valid cache or return 503 |
| MS1 → Common | Farm and owner subject | RabbitMQ enables eventual owner provisioning without circular synchronous writes | Keep farm pending and retry outbox |
| MS4 → MS5 | Completed task with measured and planned volumes | RabbitMQ decouples task write from analytics processing | Keep outbox pending or retain queued message until recovery |

Internal scope lookups use service authentication and avoid recursive membership calls. New farm access begins only after owner provisioning. The starter apps have no service-to-service traffic.
