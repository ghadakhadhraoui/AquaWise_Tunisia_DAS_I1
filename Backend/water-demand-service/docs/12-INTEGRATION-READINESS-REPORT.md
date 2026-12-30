# 12 · MS4 integration readiness report (29 Dec 2026, branch `feature/ms4-water-demand-final`, base 29bcdae)

> Written on 29 December 2026, before the final integration. The current state is in [CHECKPOINT-2-AUDIT.md](../../../Documentation/Final/CHECKPOINT-2-AUDIT.md).

Evidence words: **AUTOMATED** = an MS4 test, executed on 29 Dec 2026 · **RUN** = started and checked by hand on
29 Dec 2026 · **CODE** = read in the code of both sides, not executed · **NOT RUN** = written, never executed.

## 1. Fully implemented and tested (AUTOMATED, 62 tests, 0 failures, Java 17)

| Area | What | Test class |
|---|---|---|
| REST + CRUD | weekly plan: create (201 + `Location`), read, list by plot, revisions, update (PUT → new revision), soft delete (204, then 404) | `integration/WeeklyPlanIntegrationTest` |
| REST | one-day plan, preview, season estimate for MS5 | `service/WaterPlanForecastTest`, `service/SeasonEstimatesTest`, `calculator/WaterDemandCalculatorTest` |
| Persistence | revisions never overwritten, soft delete keeps history, rollback of a half-saved plan, two concurrent first requests → one plan | `integration/WeeklyPlanIntegrationTest` (H2 in MySQL mode) |
| Security | JWT signature/expiry, role `farmer`, JSON 401/403, owner = token `sub`, header/body owner ignored | `integration/SecurityRulesTest`, `integration/FeignWeeklyPlanHttpTest`, `integration/WeeklyPlanIntegrationTest` |
| OpenFeign | MS3 → MS1 → MS2 order, token forwarded, 401/403/404/422/5xx/timeout mapping, no redirect with the token, UUID checks | `integration/FeignWeeklyPlanHttpTest` (real HTTP servers as fake providers) |
| Messaging | event JSON (every field MS5 and MS6 read), three routing keys, outbox retry while RabbitMQ is down | `integration/WeeklyPlanIntegrationTest`, `messaging/publisher/PlanOutboxTest` |
| Errors | `{code, message, missing}` for weekly plans, ProblemDetail elsewhere, 400 for bad bodies | all of the above |
| Startup | context starts, `/actuator/health` UP | `WaterDemandApplicationTest` |

## 2. Implemented and checked by a real run (RUN, without Docker)

| Check | Result |
|---|---|
| Eureka + Gateway + MS4 started from source | MS4 and Gateway registered **UP** in Eureka |
| `GET http://localhost:8080/ms4/v3/api-docs` (Gateway → `lb://ms4-water-demand`) | 200, PUT/DELETE/revisions documented, `bearerAuth` |
| `GET http://localhost:8080/ms4/swagger-ui/index.html` | 200 |
| `/ms4/api/v1/...` without token at the Gateway; MS4 directly without/with a bad token | 401; 401 `AUTHENTICATION_REQUIRED` |

## 3. Implemented but not tested

| What | Why not | How to test |
|---|---|---|
| Docker image and compose service `ms4` | Docker is not installed on this computer | `docker compose up -d --build` |
| Config Server values (`ms4.outbox.every`, shared Feign timeouts) | Config Server not started | stack up, `GET http://config:8888/ms4-water-demand/docker` inside the network |
| MySQL (`water_estimate_db`), new nullable column `week_plan.deleted_at` | tests use H2 in MySQL mode | stack up, `docker compose logs ms4` (no schema error) |
| Real Keycloak tokens | Keycloak not started (port 8180 used by another local service) | [09-TEAM-SCENARIO.md](09-TEAM-SCENARIO.md), security checks |
| Real RabbitMQ publishing and delivery to MS5/MS6 | broker not started (tests mock `RabbitTemplate`) | scenario steps 5–7 |
| Team scenario script | needs the full stack | PowerShell syntax checked only (parser, 0 errors) |

## 4. Works with mock HTTP servers only

MS1 `GET /api/v1/plots/{id}` and `/internal/plots/{id}/access`, MS2 `/internal/weather/daily` and
`/api/v1/climate/historical`, MS3 `/internal/plantings/{id}/kc` and `/internal/plantings/{id}`. The mocks use the JSON
of the providers' own records (checked in their code at 29bcdae).

## 5. Verified with real microservices

Only **Eureka** and the **API Gateway** (real modules of this repository, run from source). No other business
microservice has been run together with MS4 yet.

## 6. Blocked by a teammate (none blocks MS4 itself)

| Teammate | Item | Effect today |
|---|---|---|
| Emna (MS5) | bind `water.plan.deleted` ([07](07-MS5-CONTRACT.md) §5) | a deleted plan stays in MS5 |
| Firas (MS6) | bind `water.plan.deleted` ([08](08-MS6-CONTRACT.md) §5) | planned days of a deleted plan stay in MS6 |
| Yesmine (MS1) | decide: refuse archived plots? ([04](04-MS1-CONTRACT.md) §5) | MS4 accepts archived plots |
| Team (front end) | buttons for PUT / DELETE / revisions | only possible through Swagger or PowerShell |

## 7. Blocked by shared infrastructure or this computer

| Item | Effect | Way out |
|---|---|---|
| Docker not installed; little free space on the system drive | no full-stack run here | install Docker Desktop with its disk image on a drive with free space, or use a teammate's computer |
| Port 8180 used by another local service | Keycloak cannot start here | stop that service (`Get-NetTCPConnection -LocalPort 8180` shows its process) before `docker compose up` |
| Shared contract docs out of date | readers see "PROPOSED" and no PUT/DELETE | team approval of the rows in §10 |

## 8. What each teammate must do next

| Teammate | Must do | Optional |
|---|---|---|
| Yesmine (MS1) | answer the archived-plot question; run [04](04-MS1-CONTRACT.md) §6 | — |
| Ghada (MS2) | run [05](05-MS2-CONTRACT.md) §6 (needs internet for Open-Meteo) | `MS2_WEATHER_DEMO` for fixed-date demos |
| Noor (MS3) | run [06](06-MS3-CONTRACT.md) §6 | `demoData` in `/kc`; `hasRole("farmer")` |
| Emna (MS5) | add the `water.plan.deleted` handling (~10 lines); run [07](07-MS5-CONTRACT.md) §6 | `hasRole("farmer")` |
| Firas (MS6) | add the `water.plan.deleted` handling (~10 lines); run [08](08-MS6-CONTRACT.md) §6 | remove the unused MS6 Dockerfile |
| Everyone | read [SHARED-INFRASTRUCTURE-STANDARD.md](SHARED-INFRASTRUCTURE-STANDARD.md); run its §9 before merging | — |

## 9. What Omar still needs to do

1. Commit this work on `feature/ms4-water-demand-final` (two commits, see the final report) and push when ready.
2. Send the five packages and the shared standard to the team.
3. Run the full stack once (Docker) and play [09-TEAM-SCENARIO.md](09-TEAM-SCENARIO.md); write the real results here.
4. Practise the live changes of [10-DEFENSE-GUIDE.md](10-DEFENSE-GUIDE.md), running the tests after each.
5. After team approval: update the shared contract docs (§10) and, if agreed, add the archived-plot check.
6. Optional added value ([11](11-EVALUATION-AUDIT.md)): GitHub Actions job, Prometheus/Grafana, Resilience4j.

## 10. Proposed shared changes (for team approval — not edited)

| File | Change |
|---|---|
| `Documentation/API-Contracts/water-demand-service.md` §7 | replace "All endpoints are PROPOSED. They do not exist in a repository yet." by "Implemented in `Backend/water-demand-service`"; add the four rows below |
| `Documentation/API-Contracts/events.md` §4 | add `WaterPlanDeleted` / `water.plan.deleted` / MS4 / MS5, MS6 / `ms5.water-plan`, `ms6.water-plan`; queue `ms5.irrigation-recorded` → `ms5.irrigation` (name used in MS5 code) |
| `Backend/docker-compose.yml` service `ms2` (optional) | `MS2_WEATHER_DEMO: ${MS2_WEATHER_DEMO:-false}` so a demo with fixed dates can be switched on |
| `Frontend/src/app/features/season.ts` (optional) | buttons "Recalculate" (PUT), "Delete" (DELETE), "History" (GET revisions) |

| Endpoint | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `GET /api/v1/water-estimates/week?plotId=` | latest revision of each plan of a plot | Front end | 200 | 400, 401, 403 |
| `GET /api/v1/water-estimates/week/{planId}/revisions` | all revisions, oldest first | Front end | 200 | 401, 403, 404 |
| `PUT /api/v1/water-estimates/week/{planId}` body `{"days": 1-7}` | calculate again → new revision, `water.plan.revised` | Front end | 200 | 400, 401, 403, 404, 422, 503 |
| `DELETE /api/v1/water-estimates/week/{planId}` | soft delete, `water.plan.deleted` | Front end | 204 | 401, 403, 404 |

No change is needed in `Backend/api-gateway`, `Backend/eureka-server`, `Backend/config-server`,
`Documentation/aquawise-realm.json`, `Backend/init.sql`, `Backend/Dockerfile` or the root `pom.xml` for MS4.

## 11. Does MS4 follow the shared-infrastructure rule?

Yes. MS4 has no own Dockerfile, compose file, Gateway, Eureka, Config Server, realm or broker. Its route
(`/ms4/**`), database (`init.sql`), compose block (`ms4`) and Config Server file (`shared/ms4-water-demand.properties`)
already exist in the shared files and were not changed. Nothing outside `Backend/water-demand-service/` was modified
(checked with `git status`). Small local differences, all harmless:

- Feign default read timeout 4 s in MS4's own file; in Docker the Config Server value (5 s) wins.
- `spring.config.import=optional:configserver:...` is in both `application.properties` and the `docker` profile
  (pre-existing; "optional" means MS4 starts without the Config Server).
- Actuator exposes `health,info,metrics` (the Angular MS4 monitor panel reads the metrics with a farmer token).

## 12. Official evaluation criteria still incomplete (Checkpoint 2 grid)

| Criterion | Points | Missing for full marks |
|---|---|---|
| Microservice: Docker + own DB | part of 1 | one successful `docker compose up` with MySQL |
| Git contribution | 1 | commits of this work (not committed yet) |
| Answers + live change | 4 | practice (guide ready) |
| Added value | 2 | one item from [11](11-EVALUATION-AUDIT.md) beyond the tests and the outbox |
| Keycloak (team) | 1.5 | demo with real tokens (Keycloak running) |
| Communication (team) | 3 | one real RabbitMQ delivery to MS5/MS6 and one real Feign chain MS4 → MS1/MS2/MS3 |
| Docker (team) | 2 | full stack healthy |
| Front end (team) | 1 | PUT/DELETE/revisions in the UI (optional for MS4's part) |

Swagger through the Gateway (1 pt) and Spring Cloud Eureka/Gateway are done (RUN); Config Server is ready but NOT RUN.
