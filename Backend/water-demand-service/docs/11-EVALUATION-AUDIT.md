# 11 · MS4 Evaluation Audit (Checkpoint 2 grid)

> Written on 29 December 2026, before the final integration. The current state is in [CHECKPOINT-2-AUDIT.md](../../../Documentation/Final/CHECKPOINT-2-AUDIT.md).

Legend: ✅ done and verified · 🟡 done, not verified end-to-end here · ❌ missing.
"Verified" means executed on 29 Dec 2026 (tests or local Eureka + Gateway + MS4 run).

## Individual work (9 pts)

| # | Criterion | Evidence | Status | Missing / risk |
|---|---|---|---|---|
| 1 | Microservice (1 pt): Docker + own DB, Eureka, Gateway with token, complete CRUD, rules, layers, errors, HTTP codes | Weekly plan CRUD (`WeeklyPlanController`), layered packages, `ApiError`, 201/200/204/400/401/403/404/409/422/503; Eureka + Gateway verified locally; `water_estimate_db` in Compose | 🟡 | Docker not installed here: run `docker compose up` once before the demo |
| 2 | Documentation via Gateway (1 pt) | `/ms4/v3/api-docs` and `/ms4/swagger-ui/index.html` → 200 through the Gateway (local run); bearer scheme, schemas with units, error codes | ✅ (local) | In Docker the URL is `http://localhost:18080/ms4/swagger-ui/index.html` (expected, not tested) |
| 3 | Git contribution (1 pt) | Own commits 883ed50, 90e4ab3/2395cdc, 888d175, f4a94a8, a6e932a, bc40f8e; branches `feature/ms4-water-demand`, `review/ms4-individual`, `integration/ms4-local-demo` | 🟡 | This work is not committed yet: see the suggested commits in the final report |
| 4 | Answers + live change (4 pts) | `10-DEFENSE-GUIDE.md` (questions, 5 practice changes) | 🟡 | Practice the changes once; run the tests after each |
| 5 | Added value (2 pts) | 96 automated tests; saved seasonal history with explained comparison ([13](13-SEASONAL-HISTORY.md)); tests incl. real HTTP mock servers and JWT; transactional outbox with retry; Actuator health/info/metrics; existing Angular MS4 monitoring panel | 🟡 | Strongest quick wins: GitHub Actions + Prometheus/Grafana (below) |

## Team work (11 pts) — what MS4 brings

| # | Criterion | MS4 evidence | Status | Missing / risk |
|---|---|---|---|---|
| 6 | Spring Cloud (2 pts) | Registered as `ms4-water-demand`; Gateway `lb://ms4-water-demand`; Feign by names; Config Server import (`docker` profile) | ✅ Eureka/Gateway (local) | — |
| 7 | Keycloak (1.5 pts) | Realm `aquawise`, roles `farmer`/`viewer`, clients `aquawise-angular`/`aquawise-postman`, export in `Documentation/aquawise-realm.json`; MS4 validates JWT and role; 401/403 tests | 🟡 | Demo with real tokens needs Keycloak (port 8180 conflict, see SHARED-INFRASTRUCTURE-STANDARD.md §10) |
| 8 | Communication (3 pts) | Sync: 4 Feign clients, errors and timeouts → 4xx/503, no partial plan (11 HTTP-mock tests). Async: outbox → `aquawise.events`, consumers MS5/MS6 verified in code | 🟡 | RabbitMQ delivery to MS5/MS6 not executed here |
| 9 | Docker / Compose (2 pts) | `ms4` service: env vars, own DB, network names, health check, `depends_on` with conditions | 🟡 | Not run on this computer |
| 10 | Shared advanced MS (1.5 pts) | Not MS4 (team: `leaf-screening`, routed `/leaf/**`) | n/a | — |
| 11 | Front end + demo (1 pt) | Angular uses MS4 preview, `POST /water-plans`, `POST/GET week` through `/api/ms4` | 🟡 | No UI for PUT/DELETE/revisions (proposal below) |

## Front end (current shared code, read-only review)

| Feature | Data source |
|---|---|
| `features/season.ts` weekly plan, plan list | **real** MS4 via Gateway |
| `features/live.ts` one-day plan | **real** MS4 `POST /api/v1/water-plans` |
| `ms4-monitor` panel | **real** Actuator metrics of MS4 |
| Previous Live Integration Demo (bc40f8e, not in this branch) | real JUnit runs with **HTTP mock** providers, local Node runner |

Minimal proposal (for the front-end owner, not edited): in `season.ts`, add
`PUT /api/ms4/api/v1/water-estimates/week/{planId}` (button "Recalculate"),
`DELETE …/{planId}` (button "Delete"), and `GET …/{planId}/revisions` (history list).

## Remaining risks

1. No Docker on this computer → full stack never started here.
2. Keycloak port 8180 is used by another local service on the MS4 computer → stop that service before the demo.
3. Events are lost if published before MS5/MS6 queues exist (keep Compose order).
4. MS5/MS6 ignore `water.plan.deleted` until they bind it.

## Suggested added value (simple, explainable)

| Idea | Effort | Where (needs team approval for shared files) |
|---|---|---|
| GitHub Actions: `mvnw -pl Backend/water-demand-service test` on each push | 20 min | `.github/workflows/ms4.yml` (root) |
| Prometheus + Grafana: add `micrometer-registry-prometheus`, expose `prometheus` | 1 h | MS4 `pom.xml` + 2 Compose services |
| Resilience4j circuit breaker on MS2 calls | 1–2 h | MS4 only; explain "open circuit = fast 503" |
| Docker run on KillerCoda (no local Docker) | 1 h | uses the existing Compose file |
