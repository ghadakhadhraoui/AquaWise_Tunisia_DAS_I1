# AquaWise professor demonstration guide

This guide is for the approved six-service AquaWise architecture. Keep the demo focused on what is running and verified. Use the labelled local fixtures; they are synthetic software-test data, not agronomic advice.

## Before the presentation

1. From the project directory, run `docker compose ps` and confirm the required services are healthy. Do not use `docker compose down -v`; that deletes the MySQL data volume.
2. Open the farmer app at `http://localhost:14200` and sign in through its Keycloak button. If a session has expired, sign in again in the app. Never put passwords or JWTs in slides or screenshots.
3. Confirm the labelled Farmer A farm, plot, weather and crop demo records are present. Avoid creating duplicates or deleting them.
4. Keep the test report and this guide open. If live sign-in or a service is unavailable, explain the state and use only the previously captured/verified evidence; do not imply a test just succeeded.

## URLs

| Component | URL | What to show |
|---|---|---|
| Angular farmer app | `http://localhost:14200` | One unified app, sign-in state, farmer dashboard and workflows |
| Spring Cloud Gateway | `http://localhost:18080` | API entry point; business paths are `/api/v1/...` and route via Eureka |
| Eureka | `http://localhost:18761` | Gateway and six approved service instances |
| Config Server | `http://localhost:18888/farm-plot-service/default` | Central configuration response; contains non-secret shared client settings |
| Keycloak | `http://localhost:18180` | Identity realm and app-driven sign-in; do not display account credentials or tokens |
| RabbitMQ Management | `http://localhost:15673` | `aquawise.events` exchange and three durable service queues; use local `.env` credentials privately |
| MS1 Swagger | `http://localhost:18081/swagger-ui.html` | Farm and plot operations |
| MS2 Swagger | `http://localhost:18082/swagger-ui.html` | Environment observations |
| MS3 Swagger | `http://localhost:18083/swagger-ui.html` | Crop catalogue, Kc and planting operations |
| MS4 Swagger | `http://localhost:18084/swagger-ui.html` | Weekly/seasonal water estimates |
| MS5 Swagger | `http://localhost:18085/swagger-ui.html` | Sources, delivery/storage history and budgets |
| MS6 Swagger | `http://localhost:18086/swagger-ui.html` | Actual irrigation, plan days and comparisons |

Swagger JSON is at `/v3/api-docs` on each corresponding service port. The reference and actual route predicates are in [api-reference.md](../architecture/api-reference.md).

## Suggested 12–15 minute sequence

1. **Start with the architecture.** Show six Spring Boot services, six MySQL schemas, one Gateway, Eureka, Config Server, Keycloak and RabbitMQ. Point to [overview.md](../architecture/overview.md) and the six approved diagrams in [approved-uml.md](../architecture/approved-uml.md). Explain that the page 24 diagram is not implemented.
2. **Sign in and show the existing farmer account.** Use the AquaWise sign-in button (Keycloak Authorization Code + PKCE). Show the `Signed in` state, never the token value.
3. **Farm and plot.** Show Farmer A’s existing labelled farm and 10,000 m² plot. Explain MS1 ownership and the rule that another farmer’s IDs do not bypass owner checks. Do not delete the populated demo farm.
4. **Environment.** Show date, ET₀ value, provider and freshness. Explicitly read `DEMO DATA - synthetic; NOT a weather observation`; show rainfall/soil as unknown or empty when not recorded.
5. **Crops.** Show the synthetic crop’s source, Kc stage and coefficient. State that suitability is `UNKNOWN` without a verified agronomic ruleset.
6. **Weekly estimate (MS4).** Use the already verified estimate `b8c9b656-c4c6-4668-840d-082ce26607ba` (2026-11-30 through 2026-12-06): 10,000 m², Kc 1.000, efficiency 0.5000, seven daily ET₀ records and 140.0000 m³ gross. Explain MS4’s OpenFeign calls to MS1, MS2 and MS3. This is a software demonstration calculation using synthetic inputs.
7. **Water budget (MS5).** Show demand, declared supply, storage and delivery fields. Unknown data must remain labelled `Unknown`; do not report a deficit/surplus when inputs are missing. MS5 also retrieves and stores the plan and irrigation event records.
8. **Irrigation journal (MS6).** Show the one existing 2.000 m³ synthetic test record and the consumed plan. Explain that `water.plan.created` is consumed by MS5 and MS6, and `irrigation.recorded` by MS5. Do not resubmit the record just to repeat the demo.
9. **Unified analytics.** Return to Dashboard. Once the signed-in session has loaded the new version, show farm/area/setup, environmental observations, crop/planting data, weekly/seasonal estimates, water budget, and planned-versus-actual journal data. The dashboard requests data only through `/api/v1` at the Gateway. If not signed in, the dashboard correctly shows the sign-in empty state.
10. **Discovery and configuration.** Open Eureka and point out Gateway plus MS1–MS6. Open the Config Server URL above; explain that no secrets are stored in the shared configuration response.
11. **Swagger.** Open all six Swagger URLs from the table. Show one representative GET and creation operation per service, generated request/response schema, bearer authorization indicator, validation/error statuses and owner-scoped path. Do not run destructive DELETE calls against populated demo records. MS2 observations, MS4 estimates, MS5 readings/deliveries and MS6 actual records are historical/append-only; they intentionally have no meaningless update/delete operations. MS1 blocks deleting a non-empty farm to protect downstream plot history.
12. **Gateway and event evidence.** Use the route table in `api-reference.md` to explain each actual route pattern and `lb://` destination. In RabbitMQ, show the exchange and queue consumers. The queues may be empty after consumption; use the persisted event IDs and database receipt counts in [test-report.md](../testing/test-report.md) as evidence of completed delivery.
13. **Close with limitations.** No live weather feed or validated crop suitability model is configured. FastAPI is an optional leaf-screening boundary and does not make AI predictions. Cross-farmer isolation and controlled token expiry remain unverified until their separate test steps are completed.

## Demo safety and evidence

- Never show a password, access token, authorization header or credential in a slide, screenshot or recording.
- Do not use MySQL admin access as a demonstration path. Services own separate schemas; the farmer-facing dashboard goes through the Gateway.
- Use [test-report.md](../testing/test-report.md) for exact passed/partial/not-tested status. Only event and API outcomes backed by stored records/logs are presented as successful.
- If Farmer A must sign in again, do so manually in AquaWise. To complete the two-farmer test later, register/sign in Farmer B in a separate browser profile and keep Farmer A’s profile/data untouched.
