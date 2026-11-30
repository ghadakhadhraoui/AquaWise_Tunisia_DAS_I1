# Requirements traceability

This checklist maps the approved pages 9–23 and project brief to the existing implementation. Page 24 is the alternative diagram and is excluded. Statuses reflect verification on 2026-11-30; detailed evidence and partial cases are in [the test report](../testing/test-report.md).

| Requirement | Implementation area | Verification status |
|---|---|---|
| Six approved services, responsibilities and ownership | `backend/services/`, [team matrix](../team-responsibilities.md), [approved UML](../architecture/approved-uml.md) | **PASS** — architecture and diagrams retained. |
| Six separate MySQL schemas and service data ownership | Compose MySQL initialization and per-service Flyway migrations | **PASS** — per-service database configuration and health verified. |
| MS1 farms, plots, irrigation setup and owner scoping | `farm-plot-service` | **PASS** — unit test/build, live Swagger, protected Gateway and prior Farmer A operations. Farm delete refuses non-empty farm (409); plot delete intentionally absent to retain referenced history. Two-account isolation remains **NOT TESTED**. |
| MS2 dated/source environment records and freshness | `agro-environment-service` | **PASS** — build/unit test, live Swagger and prior MS4 input integration. Demo weather is synthetic. |
| MS3 crop/Kc/planting and transparent UNKNOWN assessment | `crop-suitability-service` | **PASS** — build/unit tests, live Swagger and prior MS4 Kc input integration. No real suitability prediction claimed. |
| MS4 weekly/seasonal demand and OpenFeign inputs | `water-demand-service` | **PASS** — build/unit tests and successful 7-day estimate using MS1 plot/setup, MS2 ET₀ and MS3 Kc. Synthetic fixture inputs. |
| MS5 supply, storage, deliveries, budget and event receipts | `water-budget-service` | **PASS** — build/unit tests, live OpenAPI, successful plan and irrigation event receipts. New dashboard list routes match Gateway configuration; valid-token browser check of these new paths is **PARTIAL**. |
| MS6 actual irrigation, plan and difference views | `irrigation-journal-service` | **PASS** — build/unit tests, live OpenAPI and prior plan/record event integration. |
| `water.plan.created` to MS5 and MS6 | MS4 publisher, MS5/MS6 listeners, [event reference](../architecture/events.md) | **PASS** — event ID persisted by both consumers and seven daily rows sum to 140 m³. |
| `irrigation.recorded` to MS5 | MS6 publisher, MS5 listener | **PASS** — event ID and matching receipt were persisted. |
| JWT validation and farmer ownership checks | Keycloak, Gateway and service resource servers | **PARTIAL** — Farmer A signup/login and protected operations through Gateway verified; Farmer B ID-tampering isolation awaits a separate authenticated account. Controlled expiry refresh is not fully verified. |
| One Angular application and shared six-service dashboard | `frontend/farmer-app` | **PARTIAL** — production build passed; dashboard uses Gateway routes and represents missing values without zero fabrication. Authenticated live dashboard loading awaits Farmer A sign-in after session expiration. |
| Eureka, Gateway, Config Server and six Swagger contracts | `backend/platform`, service OpenAPI setup | **PARTIAL** — runtime health, registry entries, Config response, six OpenAPI JSON 200s and Swagger UI redirects verified. Authenticated Gateway forwarding has prior evidence for Farmer A farm/plot, weekly estimate and irrigation workflows; no-token checks only verified requests reached the Gateway auth filter, and all route families were not individually forwarded in this pass. |
| Docker Compose deployment | `docker-compose.yml` | **PASS** — required services healthy after final MS1 deployment; unrelated orphans left intact. |
| No fabricated weather/agronomic/AI predictions | MS2 source labels, MS3 UNKNOWN behavior, FastAPI boundary | **PASS for limits** — only labelled synthetic test values used; no live weather or validated prediction claimed. |
| Simple-English architecture, API, security, demo and team documentation | `docs/` | **PASS** — overview, six UML diagrams, responsibilities, Gateway/API reference, security, events, demo guide, checklist and current evidence report available. |
