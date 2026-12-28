# AquaWise API and Swagger reference

## Entry points

The Angular app uses the single Gateway entry point `http://localhost:18080`. Business APIs are prefixed with `/api/v1` and require a Keycloak bearer access token. Angular attaches the token through its HTTP interceptor; the Gateway validates it and the destination service applies the farmer ownership check.

Each service also exposes its own Swagger UI and OpenAPI document on the local demonstration ports:

| Service | Swagger UI | OpenAPI JSON | Gateway destination |
|---|---|---|---|
| MS1 Farm & Plot | `http://localhost:18081/swagger-ui.html` | `http://localhost:18081/v3/api-docs` | `lb://farm-plot-service` |
| MS2 Agro-Environment | `http://localhost:18082/swagger-ui.html` | `http://localhost:18082/v3/api-docs` | `lb://agro-environment-service` |
| MS3 Crop Suitability | `http://localhost:18083/swagger-ui.html` | `http://localhost:18083/v3/api-docs` | `lb://crop-suitability-service` |
| MS4 Water Demand | `http://localhost:18084/swagger-ui.html` | `http://localhost:18084/v3/api-docs` | `lb://water-demand-service` |
| MS5 Water Budget | `http://localhost:18085/swagger-ui.html` | `http://localhost:18085/v3/api-docs` | `lb://water-budget-service` |
| MS6 Irrigation Journal | `http://localhost:18086/swagger-ui.html` | `http://localhost:18086/v3/api-docs` | `lb://irrigation-journal-service` |

The OpenAPI documents define a service-specific title and description, a `bearerAuth` HTTP bearer/JWT security scheme, paths, methods, and generated request/response schemas. Java Bean Validation constraints are reflected in input schemas. Common error statuses are documented on each service controller. Swagger JSON/UI and health are public; protected business endpoints require a token. Use the Swagger **Authorize** dialog and a valid Keycloak token only in a local demonstration session; never paste a token into slides or screenshots.

## Gateway route table

These are the actual path predicates configured in `backend/platform/api-gateway/src/main/resources/application.yml`. Paths are preserved when forwarded; the destination is selected through Eureka service discovery.

| Service | Gateway URI pattern | Destination service | Main endpoint |
|---|---|---|---|
| MS1 | `/api/v1/farms`, `/api/v1/farms/**`, `/api/v1/plots/**` | `lb://farm-plot-service` | `POST /api/v1/farms` |
| MS2 | `/api/v1/environment/**` | `lb://agro-environment-service` | `GET /api/v1/environment/plots/{plotId}` |
| MS3 | `/api/v1/crops/**`, `/api/v1/crop-assessments/**`, `/api/v1/plantings/**` | `lb://crop-suitability-service` | `POST /api/v1/crop-assessments` |
| MS4 | `/api/v1/water-estimates/**` | `lb://water-demand-service` | `POST /api/v1/water-estimates/week` |
| MS5 | `/api/v1/seasonal-water-budget`, `/api/v1/water-sources/**`, `/api/v1/water-deliveries`, `/api/v1/storage-readings` | `lb://water-budget-service` | `GET /api/v1/seasonal-water-budget` |
| MS6 | `/api/v1/irrigation-records/**`, `/api/v1/plan-days/**`, `/api/v1/leaf-checks/**`, `/api/v1/differences[/...]` | `lb://irrigation-journal-service` | `POST /api/v1/irrigation-records` |

All browser API calls use the relative `/api/v1/...` path and are reverse-proxied by the Angular Nginx container to the Gateway. They do not call service host ports directly. A missing/invalid JWT is rejected with `401`; a missing discovery target is returned by Gateway as an upstream availability failure. Routes use discovery rather than fixed service addresses.

## Service operations

### MS1 — Farm & Plot

| Method | Path | Purpose / access |
|---|---|---|
| POST | `/api/v1/farms` | Create a farmer-owned farm. `201 Created`. |
| GET | `/api/v1/farms` | List only the caller’s farms and plots. |
| GET | `/api/v1/farms/{id}` | Get one owned farm. |
| PUT | `/api/v1/farms/{id}` | Update owned farm name/governorate. |
| DELETE | `/api/v1/farms/{id}` | Delete an owned farm only when it has no plots. A non-empty farm returns `409 Conflict` to protect downstream historical plot references. |
| POST | `/api/v1/farms/{farmId}/plots` | Add a plot after verifying the caller owns its farm. |
| GET | `/api/v1/farms/{farmId}/plots` | List plots for an owned farm. |
| GET | `/api/v1/plots/{id}` | Get a plot through the owner-scoped lookup used by Feign clients. |
| PUT | `/api/v1/plots/{id}` | Update owned plot area/coordinates; farm and owner links are immutable. |
| PUT | `/api/v1/plots/{id}/irrigation-setup` | Create or update the owned plot’s irrigation type/efficiency. |

Plot deletion is intentionally absent: MS2–MS6 may retain dated records referring to a plot ID, and a local hard delete would orphan that history. Farms, plots, and setups cannot be accessed by changing IDs without passing owner-scoped repository lookups.

### MS2 — Agro-Environment

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/environment/plots/{plotId}` | Return recent owner-scoped weather, climate/rainfall, and soil observations; includes missing/freshness information. |
| GET | `/api/v1/environment/plots/{plotId}/weather?from=YYYY-MM-DD&to=YYYY-MM-DD` | Return date-matched ET₀ for a bounded date range. |
| POST | `/api/v1/environment/plots/{plotId}/weather` | Append a dated, source-labelled ET₀ observation. |
| POST | `/api/v1/environment/plots/{plotId}/climate` | Append a source-labelled monthly rainfall summary. |
| POST | `/api/v1/environment/plots/{plotId}/soil` | Append a source-labelled soil observation. |

Observations are append-only to preserve provenance; no PUT/DELETE endpoint edits the historical source or timestamp. Creation validates that the caller owns the plot in MS1 through OpenFeign.

### MS3 — Crop Suitability

| Method | Path | Purpose |
|---|---|---|
| GET / POST | `/api/v1/crops` | Read the shared sourced crop catalogue / add a crop profile. |
| POST | `/api/v1/crops/{id}/kc-stages` | Add a sourced coefficient stage. |
| GET | `/api/v1/crops/{id}/kc-stages/{stage}` | Retrieve a coefficient stage. |
| POST | `/api/v1/plantings` | Record a planting after MS1 confirms plot ownership. |
| GET | `/api/v1/plantings/plots/{plotId}` | List caller-owned plantings for a plot. |
| GET | `/api/v1/crops/plots/{plotId}/active?stage=...` | Resolve the latest planting and requested Kc stage for MS4. |
| POST | `/api/v1/crop-assessments` | Save an assessment; current result is `UNKNOWN` without verified agronomic rules. |
| GET | `/api/v1/crop-assessments/plots/{plotId}` | List caller-owned assessment history. |

Crop profiles/Kc are shared reference data; plantings and assessments are farmer-owned. There is no unsupported suitability claim and no edit/delete API for historical planting/assessment evidence.

### MS4 — Water Demand

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/water-estimates/week` | Create a seven-day estimate using MS1 plot/setup, MS2 daily ET₀, and MS3 planting/Kc. `201 Created`; missing mandatory inputs are rejected. |
| GET | `/api/v1/water-estimates/week?plotId={id}` | List the caller’s weekly estimates for a plot. |
| GET | `/api/v1/water-estimates/week/{id}` | Retrieve one caller-owned estimate with daily breakdown and input provenance. |
| POST | `/api/v1/water-estimates/seasonal` | Create a seasonal aggregation from persisted weekly estimates. |
| GET | `/api/v1/water-estimates/seasonal?plotId={id}` | List caller-owned seasonal estimate summaries. |

Calculated estimates are historical planning records; no update/delete route is exposed. No rainfall deduction is applied. The formula and assumptions are returned with the estimate.

### MS5 — Water Budget

| Method | Path | Purpose |
|---|---|---|
| POST / GET | `/api/v1/water-sources` | Create a caller-owned source / list the caller’s sources. Unknown declared volume remains `null`. |
| POST | `/api/v1/water-sources/{id}/deliveries` | Append an expected delivery to an owned source. |
| GET | `/api/v1/water-deliveries` | List the caller’s expected deliveries. |
| POST | `/api/v1/water-sources/{id}/storage-readings` | Append a timestamped reading to an owned source. |
| GET | `/api/v1/storage-readings` | List the caller’s storage readings with source IDs and timestamps. |
| GET | `/api/v1/seasonal-water-budget?plotId={id}&scenario={name}&from={date}&to={date}` | Compare date-matched MS4 gross demand, source/storage/delivery supply, and actual irrigation received by MS5. |

Deliveries and storage measurements are append-only historical observations. Unknown supply is never turned into zero. The new list routes support the unified frontend dashboard and are owner-filtered in the repository query.

### MS6 — Irrigation Journal

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/irrigation-records` | Record actual water for an owned plot/date; publishes `irrigation.recorded`. |
| GET | `/api/v1/irrigation-records?plotId={id}` | List caller-owned records and matching plan differences. |
| GET | `/api/v1/irrigation-records/{id}` | Retrieve one caller-owned record. |
| GET | `/api/v1/irrigation-records/{id}/difference` | Read the calculated plan/actual difference when one exists. |
| GET | `/api/v1/plan-days?plotId={id}&from={date}&to={date}` | Read plan days consumed from MS4 events. |
| GET | `/api/v1/differences?plotId={id}` | List caller-owned differences. |
| POST | `/api/v1/leaf-checks/screen` | Optional image-validation/screening boundary; returns unavailable without a verified model. |
| GET | `/api/v1/leaf-checks?plotId={id}` | List caller-owned screening records. |

Actual irrigation and event-backed plans are retained as history. They are not editable/deletable through the farmer API; corrections must not silently rewrite the event trail.

## Status and error behavior

Creation endpoints use `201 Created`. Invalid bodies/query parameters return `400`; missing or invalid JWTs return `401`; owner-scoped missing resources return `404`; MS4 rejects incomplete mandatory calculation inputs with `422`; missing upstream services may return `503`. Error body details depend on Spring’s exception/security handling. The Swagger operations document the applicable common error statuses.
