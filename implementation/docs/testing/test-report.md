# AquaWise test and integration report

Updated 2026-11-30 after live integration checks against the local Docker Compose stack. No existing Farmer A records or containers were deleted.

## Passed

| Scenario | Evidence |
|---|---|
| Build and unit-test baseline | Previous full build completed for all six Spring Boot services and Angular. The six Spring suites reported 11 tests total; FastAPI reported 2 passing tests. The MS3 serialization correction was rebuilt successfully and its 2 tests passed. |
| Stack health and discovery | Compose showed MySQL, RabbitMQ, Keycloak, Gateway, frontend, Config/Eureka, leaf screening, and all six approved services running and healthy. Eureka listed Gateway and MS1–MS6 as UP. |
| Swagger/OpenAPI | Previously verified `/v3/api-docs` and `/swagger-ui.html` for MS1–MS6. |
| Farmer A authenticated API use | Existing Farmer A account `farmera` is enabled in the `aquawise` Keycloak realm and had an active Angular-client session. Protected Gateway requests succeeded from the signed-in app after the frontend refresh fix. No password or token was extracted. |
| Weekly estimate through MS4/OpenFeign | A weekly estimate was submitted through Farmer A’s signed-in app and persisted in MS4. The row contains plot area 10,000.00 m² (MS1), stage `Demo stage`, Kc 1.000 (MS3), efficiency 0.5000 (MS1), dates 2026-11-30–2026-12-06, and total gross demand 140.0000 m³. Its 7 daily rows each contain ET₀ 1.000 mm, ETc 1.000 mm, and gross 20.0000 m³. The MS4 implementation calls the registered Feign clients for MS1 plot, MS2 weather range, and MS3 active crop stage, then stores the returned values. This confirms the integrated request completed with those service-owned inputs. |
| `water.plan.created` from MS4 to MS5 and MS6 | MS4 estimate ID/business key `b8c9b656-c4c6-4668-840d-082ce26607ba` emitted event ID `794f5827-295b-4640-b0cd-b23c91f649f5`. MS5 `supply_db.received_events` contains one `water.plan.created` row with that exact event ID, business key, plot, owner, date, and 140.000 m³. MS6 `journal_db.received_events` contains the same event ID/business key; `journal_db.plan_days` contains 7 daily rows of 20.000 m³, totaling 140.000 m³. RabbitMQ shows 0 queued messages and 1 consumer on each plan queue. |
| `irrigation.recorded` from MS6 to MS5 | Farmer A submitted one record through the signed-in Irrigation Journal screen: record ID 1, plot 1, date 2026-11-30, 2.000 m³. MS5 stored one `irrigation.recorded` receipt, event ID `f0771b03-d54f-4aee-8762-51bab76a62a9`, business key `0c7f16f4-3b08-3c17-8fed-fe5b1096ded2`, matching plot/owner/date/volume. The journal database contains exactly one irrigation record totaling 2.000 m³. The MS5 irrigation queue has 0 pending messages and 1 consumer. |
| Queue consumers and recent logs | RabbitMQ reported one consumer and zero pending messages for `ms6.water-plan.v1`, `ms5.water-plan.v1`, and `ms5.irrigation-recorded.v1`. Scanning the last 20 minutes of Gateway, six service, and frontend logs found no `ERROR`, `FATAL`, exception, connection-refused, or failed-start matches. |
| Demo-data disclosure | The weather provider is `DEMO DATA - synthetic; NOT a weather observation`; crop source and farm/plot metadata are likewise marked demonstration-only. The estimate is a workflow check, not an agricultural recommendation. |

## Fixed during verification

| Issue | Resolution and evidence |
|---|---|
| MS6 previously resolved Eureka to `localhost:8761` | Bound `EUREKA_URL`, rebuilt/restarted MS6, and confirmed healthy registration as `IRRIGATION-JOURNAL-SERVICE`. |
| Frontend reused an expired Keycloak access token | Updated the Angular request interceptor to run `keycloak.updateToken(30)` before protected API requests. Frontend production build and healthcheck passed; the existing Farmer A session remained signed in and subsequent protected reads succeeded. |
| MS3 crop catalogue Kc fields were not serialized as usable stage data | Added explicit Kc response DTO mapping, rebuilt MS3, and confirmed the UI displayed `Demo stage · Kc 1` and the MS4 estimate persisted Kc 1.000. MS3’s two tests passed. |

## Failures found and resolved

- Before the token-refresh correction, a protected request made with an expired access token returned `401 Unauthorized` even though Farmer A’s Keycloak SSO session was active. The Angular interceptor now refreshes with `keycloak.updateToken(30)` before API requests. Subsequent protected reads succeeded after rebuilding the frontend. A forced-expiry test remains unverified, as noted below.
- MS3’s Kc response was initially unusable by the frontend due to entity serialization. The explicit DTO mapping fixed the display and enabled the successful integrated weekly estimate above.
- No matching application error/exception lines were found in the latest 20-minute log scan; there are no known unresolved service failures from this run.

## Not passed or not yet verified

| Scenario | Status |
|---|---|
| Two-farmer owner isolation (read/update/delete by changing IDs) | **Not tested.** Farmer B has not been registered or authenticated. The computer-use skill prohibits automating the authentication/registration dialog and credential entry must be completed by the user; the available browser-control tool does not expose the required takeover flow. Farmer A’s data remains unchanged. A real Farmer B JWT/session is needed to execute the cross-owner requests. |
| Controlled access-token expiry/refresh assertion | **Partially verified.** A previous expired-token request returned 401, prompting the interceptor fix. After rebuild, Farmer A remained signed in and protected calls succeeded. We did not force expiration or independently capture a refresh response, so a deterministic refresh test remains outstanding. |
| Live weather / agronomic validity | **Not tested and not claimed.** The input data is clearly synthetic; no real weather observation, agronomic recommendation, or AI prediction was asserted. |
| RabbitMQ duplicate-delivery/idempotency replay | **Not tested.** The versioned event consumers and deduplication code are present; this run verified one event per requested workflow, not a replay. |

## Integration evidence snapshot

- MS1: 1 Farmer A-labelled farm, 1 plot (10,000 m²), and 1 irrigation setup (efficiency 0.5).
- MS2: 7 dated ET₀ snapshots, each 1.000 mm, all labelled synthetic/non-observational.
- MS3: 1 synthetic crop, 1 Kc stage (`Demo stage`, 1.000), and 1 planting.
- MS4: 1 weekly estimate, 7 daily rows, 140.0000 m³ gross total.
- MS5: 1 `water.plan.created` receipt and 1 `irrigation.recorded` receipt.
- MS6: 1 plan receipt, 7 plan-day rows totaling 140.000 m³, and 1 irrigation record totaling 2.000 m³.
- RabbitMQ: all three event queues drained; each has one active consumer.

## Remaining action for cross-owner verification

Register Farmer B through AquaWise’s existing sign-up flow in a separate browser profile so Farmer A’s signed-in session stays intact. Complete the credential and any terms step yourself; do not send credentials or tokens in chat. Once Farmer B is signed in, the test can use that session to attempt read, update, and delete of Farmer A’s farm and plot by their IDs, and verify denial plus unchanged Farmer A data.

## Orphan containers

Earlier inspection identified `aquawise-discovery-1` and `aquawise-ms3-crop-suitability-1` as containers from a separate Compose project under `C:\Users\Legion\Downloads\aquawise-platform\aquawise-platform`. They own ports 8761 and 8083, respectively. Their logs showed routine Eureka activity without matched ERROR/FATAL lines. They remain untouched because they belong to the other project.

## Final presentation-readiness checks (2026-11-30)

| Scenario | Status | Evidence |
|---|---|---|
| Current frontend and backend build | **PASS** | The latest Angular production bundle completed. Maven package/test builds for all six services passed 11 unit tests total (MS1 1, MS2 1, MS3 2, MS4 2, MS5 3, MS6 2); the final MS1 rebuild after its delete guard and OpenAPI correction also passed its 1 test. |
| Compose runtime | **PASS** | `docker compose ps` showed MySQL, RabbitMQ, Keycloak, Gateway, Eureka, Config Server, Angular, FastAPI leaf boundary and all six Spring services healthy. The two orphan containers remain running and untouched. |
| Live Swagger UI and OpenAPI endpoints | **PASS** | For ports 18081–18086, each `/v3/api-docs` returned HTTP 200 and each `/swagger-ui.html` returned the expected HTTP 302 redirect to the UI. Parsed live OpenAPI titles were MS1 Farm & Plot, MS2 Agro-Environment, MS3 Crop Suitability, MS4 Water Demand, MS5 Water Budget and MS6 Irrigation Journal; each included a JWT bearer scheme and its service paths. Final MS1 contract has 5 paths, farm/plot PUT, and 409 only on deleting a populated farm. |
| Gateway route/auth behavior | **PARTIAL** | Gateway health returned 200. No-token GETs to representative MS1–MS6 route prefixes, plus new MS5 `/water-deliveries` and `/storage-readings`, returned 401 at the Gateway security filter. That demonstrates the requests reached the Gateway auth layer, but by itself does not prove downstream forwarding. Earlier authenticated Farmer A workflows verified Gateway forwarding for farm/plot, weekly estimate and irrigation operations. The dashboard-only MS5 paths and authenticated forwarding for every route family were not tested in this pass. Configured `lb://` destinations and route predicates are documented in the API reference. |
| Eureka discovery | **PASS** | Live registry response listed API-GATEWAY and each of MS1–MS6 with status UP after final MS1 deployment. |
| Config Server | **PASS** | `GET /farm-plot-service/default` returned a Config Server environment with the expected shared Feign timeouts and actuator exposure settings; no secret appeared in the response. |
| Unified analytics dashboard | **PARTIAL** | Dashboard component was added to the existing single Angular app, requests six-service data through Gateway `/api/v1` paths, preserves unknown values, has per-source empty/error handling and responsive layout; production build passed. A live populated Farmer A dashboard render could not be rechecked because the browser session had expired during deployment and is currently in Guest mode. |
| Final service log scan | **PASS with non-fatal warnings** | No application ERROR/FATAL, uncaught exception, or failed-start pattern was found for the deployed services in the recent log review. Gateway emitted a Spring Cloud Gateway dependency deprecation warning; Eureka emitted transient lease-cancel/replication 404 warnings during service restarts. All services subsequently registered UP and health checks passed. |
| Farmer B isolation and controlled refresh expiry | **NOT TESTED / PARTIAL** | No Farmer B account was created; the user must complete the existing signup/login flow in a separate browser profile before cross-owner read/update/delete attempts can be made. The refresh interceptor fix is present and previous protected reads worked after it; a deliberately forced expiry and observed refresh success remain unverified. |

The already-passed Feign and event workflows above were retained as evidence and were not resubmitted, avoiding duplicate plans or irrigation records. All agricultural fixture inputs remain synthetic and clearly labelled.
