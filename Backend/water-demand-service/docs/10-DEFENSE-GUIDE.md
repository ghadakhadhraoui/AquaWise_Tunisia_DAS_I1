# 10 · Defense Guide (simple English)

> Start with the shorter [MS4-DEFENSE-GUIDE.md](../../../Documentation/Final/MS4-DEFENSE-GUIDE.md). This page has more detail.

Open the folder `Backend/water-demand-service` in VS Code. `Ctrl+P` opens a file by name.

## 1. What MS4 does

**What:** MS4 calculates how much water a crop needs.
**Why:** a farmer must know how many m³ to plan before irrigation.
**Formula:** `ETc = ET0 × Kc`, `crop use = ETc × area / 1000`, `gross = crop use / efficiency`.
**Where:** `calculator/WaterDemandCalculator.java`.
**Example:** ET0 6 mm, Kc 1.15, 5000 m², efficiency 0.9 → ETc 6.9 mm → 34.5 m³ → 38.33 m³.
**Show:** Swagger → `GET /api/v1/water-estimates/preview` with these numbers.

## 2. Layers (one job per class)

| Layer | Job | Open |
|---|---|---|
| controller | HTTP: URL, status code | `WeeklyPlanController.java` |
| service | rules and order of the work | `WeeklyPlanService.java` |
| calculator | math only | `WaterDemandCalculator.java` |
| client | calls to MS1, MS2, MS3 | `client/ms3/CropSuitabilityClient.java` |
| repository | database | `WeeklyPlanStore.java` |
| messaging | RabbitMQ | `PlanOutbox.java` |

Say: "A controller never calls the database. It calls a service."

## 3. CRUD on the weekly plan

| Action | HTTP | Code | Method |
|---|---|---|---|
| Create | `POST /week` | 201 + Location | `WeeklyPlanService.create` |
| Read | `GET /week/{id}`, `GET /week?plotId=` | 200 | `get`, `ofPlot` |
| Update | `PUT /week/{id}` `{"days":3}` | 200 | `update` → `create` again |
| Delete | `DELETE /week/{id}` | 204 | `delete` → `WeeklyPlanStore.delete` |
| History | `GET /week/{id}/revisions` | 200 | `revisions` |

**Why is UPDATE a new revision?** The old numbers stay for history. MS5 and MS6 get `water.plan.revised`.
**Why soft delete?** The history stays in MySQL. The API answers 404 after the delete. MS5/MS6 get `water.plan.deleted`.

## 3b. Seasonal history ([13](13-SEASONAL-HISTORY.md))

**What:** the farmer saves a season (LOW, TYPICAL, HIGH), reads it later and compares two of them.
**Why save?** After the harvest MS3 gives no Kc, and MS2 replaces its climate with newer years. The saved row stays the same.
**Where:** `SeasonalHistoryService.save` → `SeasonEstimateService.readInputs` + `calculate` → `SeasonalEstimateStore.save`.

| Question | Answer |
|---|---|
| Does looking at the MS5 budget save something? | No. MS5 calls the internal endpoint. Only `POST /season` saves. |
| Double click? | A fingerprint (SHA-256) and a unique key: one row. The second request gets 200 with the same id. |
| Why two tables? | The inputs once, the results for each month and scenario. One transaction saves both. |
| Why does a comparison not say the cause? | Several inputs can change together. MS4 lists the facts and does not guess. |
| Efficiency unknown? | Gross volume `null`, and the gross difference is `null` too. Never 0. |

**Practice change:** set `LABEL_LIMIT` to 50 in `SeasonalHistoryService`, or refuse to compare two different crops in
`SeasonalComparison.compare` (add one `obstacles` line). Run the tests after it.

## 4. Eureka and Gateway

- MS4 registers with the name `ms4-water-demand` (`application.properties`, `spring.application.name`).
- The Gateway route `lb://ms4-water-demand` asks Eureka for an address. `StripPrefix=1`: `/ms4/api/...` → `/api/...`.
- Show: `http://localhost:8761` (MS4 is UP), then `http://localhost:18080/ms4/swagger-ui/index.html`.

## 5. Keycloak security

- `security/SecurityConfig.java`: no token → **401**; token without role `farmer` → **403**.
- `security/KeycloakRoleConverter.java`: Keycloak puts roles in `realm_access.roles`; Spring wants `ROLE_farmer`.
- Owner = token `sub` (`WeeklyPlanController.owner`). Another farmer → **403 `PLAN_NOT_OWNED`**.
- Show: test `integration/SecurityRulesTest.java` (green), or curl without token / with `viewer`.

## 6. OpenFeign (synchronous)

- `@FeignClient(name = "ms3-crop-suitability")`: a name, not a URL. Eureka gives the address.
- The user token is forwarded (`FeignWeeklyPlanProvider.bearer`).
- Errors: `FeignWeeklyPlanProvider.call` turns 401/403/404/422/5xx/timeout into `ProviderException`;
  `WeeklyPlanService.fetch` turns it into an HTTP answer with a clear code.
- Timeouts: `application.properties` (`ms2-weather` 6 s, `ms2-climate` 16 s, default 4 s).
- **Key sentence:** "If one provider fails, I save nothing. There is never a half plan."

## 7. RabbitMQ (asynchronous) and the outbox

- `PlanOutbox.add()` saves the event **in the same transaction** as the plan (`WeeklyPlanStore.save`).
- After the commit, `send()` publishes to exchange `aquawise.events`.
- RabbitMQ down? The plan is saved. `sendAgain()` retries every 20 s (`@Scheduled`).
- Duplicates are possible, so MS5/MS6 drop a known `eventId`.

## 8. Docker

- `Backend/Dockerfile` builds every module (`MODULE` argument). `docker-compose.yml` service `ms4`:
  port 8084, own database `water_estimate_db`, `depends_on` MySQL, RabbitMQ, Keycloak, Eureka, Config, MS6.
- Inside Docker, services use names (`mysql`, `rabbitmq`, `eureka`), not `localhost`.

## Likely questions — short answers

| Question | Answer |
|---|---|
| Why BigDecimal in weekly plans? | Exact decimals; money-like volumes must not lose digits. |
| Why `@Transactional` on `save`? | Plan, days and event are saved together, or nothing. |
| Two requests at the same time? | Unique key + row lock (`PESSIMISTIC_WRITE`): revisions 1 and 2, one plan. Test `concurrentInitialRequests…`. |
| Why check the token in MS4 if the Gateway checks it? | Other services call MS4 directly (MS5). Defense in depth. |
| Why not trust `ownerSub` in the body? | Anyone can write a body. Only the signed token is trusted. |
| What if ET0 is missing? | 422 `ET0_MISSING` with the dates. MS4 never uses 0. |
| What is `lb://`? | Load-balanced: the Gateway picks an instance from Eureka. |
| What is the Config Server for? | Shared settings (timeouts, outbox delay) in one place, profile `docker`. |
| Why an interface `WeeklyPlanProvider`? | Tests replace MS1/MS2/MS3 with a mock; the service does not change. |

## Practice live changes (try each, then run the tests)

1. **Change the max days from 7 to 10:** `WeeklyPlanService.endDate` (`request.days() > 7`) and the error text;
   also `@Schema(maximum = "7")` in `WeeklyPlanRequest`. Test `rejectsInvalidDayCount…` will fail: update it.
2. **Add a field `totalGrossLiters` to totals:** `WeeklyPlanResponse.Totals` + `WeeklyPlanMapper.toResponse`
   (`grossM3 × 1000`).
3. **Change the outbox delay to 10 s:** `ms4.outbox.every=PT10S` in `application.properties`
   (Docker: `Backend/config-server/.../ms4-water-demand.properties`).
4. **Refuse efficiency below 0.3:** `WeeklyPlanService.create`, near `efficiency.signum() <= 0`.
5. **Add role `viewer` to read only:** `SecurityConfig`: `.requestMatchers(HttpMethod.GET, "/api/v1/water-estimates/week/**").hasAnyRole("farmer","viewer")`.

Run tests: `.\mvnw.cmd -o -pl Backend/water-demand-service test` (from the project root).

## Show failure scenarios

| Scenario | How | Expected |
|---|---|---|
| No token | curl without header | 401 |
| Wrong role | `viewer` token | 403 |
| Not your plan | `farmer2` GET a `farmer` plan | 403 `PLAN_NOT_OWNED` |
| MS2 down | `docker compose stop ms2`, POST week | 503 `WEATHER_UNAVAILABLE`, no row |
| RabbitMQ down | `docker compose stop rabbitmq`, POST | 201; log "waits for RabbitMQ"; start → event sent |
| Without Docker | run `FeignWeeklyPlanHttpTest` in VS Code | 11 green: 503, timeout, 422, 401/403/404 |
