# AquaWise — Technical Architecture Proposal v1

**Status: team-approved functional idea, technical design proposed; NOT professor-approved and NOT implemented.**
**Basis:** ESPRIT AWD 2026–27 Mini-project presentation, module sheet, user's six-member team/professor comments, agreed farm journey, verified vendor documentation. This proposal supersedes earlier Option E/F/G service *business meanings*; old diagrams should not be presented as current without reconciliation.

## 1. Business story and scope

A farmer in Kairouan registers a farm and plots; sees environmental context; receives **explainable crop suitability suggestions**, selects a crop; sees reference crop-water-demand estimates for days/week; explores low/typical/high historical climate **scenarios** for coming months and compares these with stated water sources; records actual irrigation; sees exceptions with context; optionally uploads a leaf image for **pretrained disease-class screening**. No model is trained. No automatic pump action or definitive agronomic diagnosis. All sample quantities are illustrative, not measured project results.

### Student-owned microservices

| ID | Service | Owns (database) | First usable feature | Hard boundary |
|---|---|---|---|---|
| MS1 | Farm & Plot | Farm, Plot, ownerSub, area, coordinates, irrigation setup | Owner creates two plots, one owner only | Does NOT issue passwords/tokens (Keycloak does) |
| MS2 | Agro-Environment | WeatherSnapshot, ClimateHistoricalSummary, SoilObservation, SoilMapEstimate, provenance | Weather + historical climate + optional soil profile | Must verify plot owner against MS1 before showing/changing private soil |
| MS3 | Crop Suitability & Seasons | CropProfile (seeded references), CropAssessment, Planting | Show two candidate crops with reasons/UNKNOWN; confirm planting | Does not calculate cubic-metre crop demand |
| MS4 | Water Demand Estimates | DailyEstimate, WeekEstimate, SeasonalEstimate, method version, input provenance | Daily + week estimates per plot; optional seasonal scenarios | Sole service for ETc / water-volume formulas; not an exact pumping schedule |
| MS5 | Seasonal Water Budget & Supply | WaterSource, Delivery, StorageReading, ScenarioBudget, latest plan-day copy, recorded-use copy | Historical monthly low/typical/high scenario + water delivery tracking | Does not duplicate MS4 equations; no balance/depletion for no-storage users |
| MS6 | Irrigation Journal & Analytics | IrrigationRecord, plan-day copy, anomalies, optional leaf-screening result metadata | Log an irrigation and flag a large plan-versus-recorded discrepancy | Cannot claim root cause, actual savings or validated disease diagnosis |

**Shared additional service (subject to professor confirmation):** Python + FastAPI, pretrained plant-leaf disease image classification, stateless. Called by MS6 over internal REST; image can be processed without persistent image storage in MVP. Model to be selected ONLY after licence + real-world test. The documented PlantVillage MobileNetV2 model is a candidate to test, NOT an accepted final model; its field generalization is uncertain. Maintain a simple real Java→Python inference contract. If chosen model proves unsuitable, choose a *different verified pretrained model or professor-approved function* rather than removing required diversity.

### Data ownership and databases

One database per **Spring Boot service**: `farm_db`, `environment_db`, `crop_db`, `water_estimate_db`, `supply_db`, `journal_db`. Preferred for novice team: six independent MySQL databases/credentials on one MySQL instance, subject to professor acceptance. Databases never queried directly by other services. Advanced shared database in older *four-person example* does not establish what six-person team must use; request written professor clarification. Use JPA on Java services; optional database schema migrations. Store water values with units and provenance; if value unknown use null/UNKNOWN, never zero.

For MS2 farmer-private soil: MS2 `GET /internal/plots/{id}/access` on MS1 with forwarded validated user JWT, or MS1 retrieves and validates the owner before a service-authorized read. The Gateway must not expose `/internal/**`. In a classroom prototype network isolation + validated tokens is a simplified baseline; a production deployment should add service identities/permissions.

### Environmental data providers

- Weather/ET0 and historical climate: Open-Meteo API; save `provider`, `fetchedAt`, units and timezone; use cached fixtures with explicit `DEMO_DATA` label if remote provider is unavailable, never silently invent readings.
- Soil: user-declared approximate texture; optional lab result; ISRIC SoilGrids site has said its simple REST interface is temporarily paused. Its WCS alternatives need a feasibility test. **Do not make automatic soil-map lookup a required critical path.** Keep manual entry functional and preserve source differences.
- Crop requirements: seeded reference records with source citation, local applicability notes and planting-stage coefficients. No pass/fail hard agronomic verdict from one uncertain pH map value. Recommendations are supported candidates, not a claim of best commercial crop or yield.

## 2. Logical communication diagram

```mermaid
flowchart TB
  Farmer[Farmer] --> UI[Angular Web Frontend]
  UI -. OIDC PKCE login .-> KC[Keycloak]
  UI -->|JWT + REST| GW[Spring Cloud Gateway]
  GW --> S1[MS1 Farm & Plot]
  GW --> S2[MS2 Agro-Environment]
  GW --> S3[MS3 Crop Suitability]
  GW --> S4[MS4 Water Demand]
  GW --> S5[MS5 Water Budget]
  GW --> S6[MS6 Journal & Analytics]
  S2 -->|REST ownership check| S1
  S3 -->|REST plot owner + coords| S1
  S3 -->|REST soil + climate context| S2
  S4 -->|REST plot area & efficiency| S1
  S4 -->|REST ET0 & climate| S2
  S4 -->|REST crop Kc & planting| S3
  S5 -->|REST seasonal estimate| S4
  S5 -->|REST farm owner check| S1
  S6 -->|REST plot owner check| S1
  S6 -->|REST weather history when explaining anomalies| S2
  S6 -->|REST image inference| PY[Shared FastAPI + pretrained model]
  S2 -->|HTTPS| OM[Open-Meteo]
  S2 -. optional soil estimate .-> SOIL[SoilGrids / WCS if tested]
  S4 -->|plan.created or revised, daily quantities| MQ[RabbitMQ]
  S6 -->|irrigation.recorded| MQ
  MQ -->|plan events| S5
  MQ -->|plan events| S6
  MQ -->|recorded events| S5
  subgraph Shared platform
    EU[Eureka]:::infra
    CFG[Spring Cloud Config Server]:::infra
  end
  GW -. service lookup .-> EU
  S1 -. discovery and config .-> EU
  S2 -. discovery and config .-> EU
  S3 -. discovery and config .-> EU
  S4 -. discovery and config .-> EU
  S5 -. discovery and config .-> EU
  S6 -. discovery and config .-> EU
  GW -. central settings .-> CFG
  classDef infra fill:#eef,stroke:#99c;
```

**NOTE:** Each Spring Boot MS has its own DB, all register with Eureka, all fetch appropriate configuration from Config Server, and each verifies JWTs with Keycloak public keys. Omitted repetitive edges in Mermaid for legibility. Docker Compose starts containers but is *not* a runtime service that requests flow through.

## 3. Exactly when to use synchronous REST vs asynchronous RabbitMQ

### REST: necessary *right now*, response needed before action completes

| Caller -> receiver | Why now? | If unavailable |
|---|---|---|
| MS2 -> MS1 | Private soil belongs to a real plot owner | Do not return/edit private soil; explicit error |
| MS3 -> MS1 & MS2 | Validate plot, obtain selected environmental snapshot for crop screening | For missing weather/soil, show UNKNOWN rather than fake a suggestion |
| MS4 -> MS1, MS2, MS3 | Need area + ET0 + crop Kc before formula | No finalized plan if any essential input missing; 503 if dependency offline |
| MS5 -> MS4 | Need one authoritative seasonal estimate for each climate scenario | Scenario status pending/unavailable, never a duplicated calculation |
| MS6 -> MS1 | Owner check on irrigation record | Reject create on unverified ownership |
| MS6 -> MS2 | Weather context when examining a past exceptional period | Show comparison without weather explanation |
| MS6 -> Python | User uploaded leaf photo and waits for result | Only image feature unavailable; other app functions continue |

The browser requests each business feature via Gateway; it does not call all six in a single chain. MS1 coordinates and owns farm; MS2 owns environmental details; MS3 owns crop profiles; MS4 alone computes water demand.

### RabbitMQ: *something has happened*, multiple consumers can process later

1. MS4 publishes `water.plan.created` or `water.plan.revised` containing `eventId`, `planId`, `revision`, `ownerSub`, `farmId`, `plotId`, and **all daily `grossM3`** amounts, not only a weekly sum. MS5 saves a read-only demand copy for its budget; MS6 saves plan-day comparison values.
2. MS6 publishes `irrigation.recorded` containing `eventId`, user/farm/plot, day, quantity if known, and declaration provenance. MS5 updates its recorded-use view if quantity known.
3. Each consumer records processed `eventId` with a unique constraint and handles older revisions so redelivery does not double count. Queue durable/persistent where appropriate; acknowledge only on successful processing. Do not claim exactly-once delivery or that DB commit and publish are automatically atomic. For the first coursework milestone a reliable demonstrated path with duplicate protection is sufficient; consider transactional outbox later if required.

The event is never used when MS4 still lacks the plot area needed to compute. It must **wait on REST** for that.

## 4. API contract examples (PROPOSED)

| Owner | Endpoint | Purpose |
|---|---|---|
| MS1 | `POST /api/v1/farms`, `POST /api/v1/farms/{farmId}/plots` | Farm, plots, ownerSub from verified token |
| MS1 | `GET /api/v1/plots/{plotId}` | Plot area, location, irrigation setup |
| MS2 | `GET /api/v1/environment/plots/{plotId}` | Soil + weather summaries, source, timestamp, missing fields |
| MS2 | `PUT /api/v1/environment/plots/{plotId}/soil` | Declared soil fields, ownership validation |
| MS2 | `GET /api/v1/climate/historical?lat=&lon=&from=&to=` | Historical climate, with source |
| MS3 | `POST /api/v1/crop-assessments` | Explainable possible crop suggestions with WARN/UNKNOWN |
| MS3 | `POST /api/v1/plantings` | Confirm crop and planting date for a plot |
| MS3 | `GET /internal/plantings/{id}/kc?from=&to=` | Stage coefficient series for MS4 |
| MS4 | `POST /api/v1/water-estimates/week` | Daily/weekly ETc and water volumes (not pumping order) |
| MS4 | `POST /internal/water-estimates/season` | Per-scenario seasonal calculation requested by MS5 |
| MS5 | `POST /api/v1/water-sources`, `POST /api/v1/water-deliveries` | Declare storage/supply, expected and actual turns |
| MS5 | `GET /api/v1/seasonal-water-budget?plantingId=&months=` | Low/typical/high demand and conditional water availability |
| MS6 | `POST /api/v1/irrigation-records` | Declared water used, duration, flow, note |
| MS6 | `GET /api/v1/irrigation-analytics?plotId=&from=&to=` | Compare planned and recorded, flag unexplained discrepancies |
| MS6 | `POST /api/v1/leaf-checks` | Upload and proxy request to shared FastAPI |
| Python | `POST /predict-leaf`, `GET /health` (internal only) | Classification of supported leaf classes |

**Units:** `areaM2`, `et0Mm`, `etcMm`, `grossM3`, `flowLps`, `durationMin`, `pH`, `temperatureC`. Local calendar dates `Africa/Tunis`, timestamps UTC; no `MEASURED` without a real instrument. Plan water estimate formula illustrative: `ETc_mm = Kc * ET0_mm`; `crop_use_m3 = ETc_mm * area_m2 / 1000`; optional gross irrigation planning approximation `gross_m3 = crop_use_m3 / declared_efficiency`, not a definitive safe irrigation prescription; don't subtract all forecast rain as effective irrigation.

**Example event (illustrative):**

```json
{
  "eventId": "<uuid>",
  "eventType": "WaterPlanCreated",
  "schemaVersion": 1,
  "planId": "<uuid>",
  "revision": 1,
  "ownerSub": "<verified-user-id>",
  "farmId": "<uuid>",
  "plotId": "<uuid>",
  "days": [
    {"date": "2027-07-05", "grossM3": 25.0},
    {"date": "2027-07-06", "grossM3": 26.0}
  ]
}
```

## 5. Technology decisions and reasons

| Component | Recommended choice | Reason | Caution |
|---|---|---|---|
| Individual services | Java + Spring Boot | Required for each of six students by user's latest teacher message | Use workshop pom versions first; do not claim chosen versions were built |
| Dependencies | Maven Wrapper, Spring Web, Spring Validation, Spring Data JPA | Simple standard stack, DTO validation, easy persistence | Do not mix incompatible Spring Cloud release trains |
| REST interservice | Spring Cloud OpenFeign (for course alignment) | Module sheet **explicitly has Workshop 4: OpenFeign** | Vendor considers feature-complete; newer projects may use Spring HTTP Service Clients |
| Async events | RabbitMQ + Spring AMQP | Module sheet **explicitly names RabbitMQ workshop**; natural fan-out for plan created and recorded irrigation | Duplicate handling essential |
| Frontend | Angular (team preference) | One frontend and clear screens | Course requires frontend, not Angular specifically; all business traffic via Gateway |
| Gateway | Spring Cloud Gateway | Mandatory; only public business API entry | Avoid exposing `/internal/**`; explicit routes, auth |
| Discovery | Eureka | Mandatory; service addresses by logical name | Eureka is directory, not database/message broker |
| Configuration | Spring Cloud Config Server | Mandatory; common settings outside binaries | Do not store secrets in public repo |
| Auth | Keycloak + JWT validated by Spring Security | Mandatory; one owner in MVP | Keycloak authenticates; MS1 authorizes plot ownership; Docker issuer hostname must match |
| Data stores | 6 isolated MySQL DBs, JPA | Easier for team, transaction + unique event ID | Confirm advanced DB/shared-service requirement with professor |
| External agriculture | Open-Meteo; SoilGrids optional | Weather/ET0/historical useful; approximate soil by location if available | SoilGrids point REST paused; fallback manual soil, do not block farm creation |
| Shared AI | FastAPI + tested pretrained leaf model | Real different tech; no retraining | verify model licence/classes/real-world quality; stateless acceptable only after teacher confirmation |
| Documentation | springdoc OpenAPI / Swagger UI | Required per individual service | Choose compatible springdoc version with actual Spring Boot line |
| Operations | Docker + Docker Compose; GitHub issues/project board | Mandatory Docker and reproducible running; per-student commits | Test on weakest student laptop |
| Quality | JUnit, MockMvc, tests for rules, HTTP fixtures | Individual proof; first test arithmetic and permission logic | None of the scenarios are actual tests until executed |

**Spring version compatibility example (not pinned):** Spring Cloud 2025.1.x supports Boot 4.0.x and, from 2025.1.2, Boot 4.1.x. If instructor workshops use a different supported pair, keep course pair that builds. This repo has not been inspected for actual `pom.xml`.

## 6. Failures and honest labels

- Open-Meteo offline: show cached timestamped data if allowed; otherwise weather unavailable and no invented daily plan.
- SoilGrids offline: manual soil, map estimate marked unavailable; still allow user to create farm.
- MS1 unavailable: reject private soil reads/changes and unauthorized plan changes, no trust in provided owner ID.
- MS2 unavailable: MS3 can return UNKNOWN for optional environmental checks, MS4 cannot compute new plan if essential ET0 missing.
- MS4 unavailable: existing plans and irrigation journal remain readable; new seasonal forecast cannot be generated unless a previously saved scenario is displayed as old.
- RabbitMQ down: independent journal records/plan persistence can be saved, but copies in MS5/MS6 may lag; show sync status, never quietly imply update succeeded. A later reliable retry/outbox may be needed.
- Python model down: report unavailable; no change to irrigation planning. Inference predictions are candidate symptom classes, not diagnosis, medicine recommendation or water advice.
- No storage and unknown delivery volume: show dates and delays, **never** a depletion date or sufficiency percentage.
- Week usage differs: describe discrepancy, historical/weather context, and unknown cause. Do not claim 'water saved' or 'leak detected'.

## 7. Work allocation (suggestion; update to actual students)

| Individual owner | Personal minimum | Shared task lead (separate review) | Main test |
|---|---|---|---|
| MS1 | farm & two plots, ownership, irrigation setup | Keycloak + access review | Other owner cannot read plot |
| MS2 | weather/history/soil source, timeout/stale rules | Soil data availability + Open-Meteo | External API outage; data timestamp |
| MS3 | two crops, stage Kc, recommendation reasons | Eureka + Config Server | Missing soil returns UNKNOWN, not invented pass |
| MS4 | daily/weekly & seasonal water estimates | API contract/units steward | Hand-check ETc calculations; missing ET0 errors |
| MS5 | scenarios, delivery log, no-storage rule | Review RabbitMQ plan consumer | No depleted tank for direct-turn farm |
| MS6 | journal, anomaly logic, event consumer, leaf upload proxy | Docker + Python AI integration jointly | Duplicate event does not double count |

**Fairness warning:** MS4/MS5/MS6 are likely heavier than MS1. Shared jobs must be redistributed by skill; no unverified claim of equal hours. Don't start implementation until S4 design approval except minimal skeleton if instructor explicitly authorizes it.

## 8. Build sequence after professor approval

0. Confirm team repo + owners + professor decisions (FastAPI stateless/database, model scope, software versions).
1. Freeze main endpoint/event JSON, data owners, units, authorization tests, Git tickets.
2. Create the six **approved** Spring Boot services with GET `/hello`, each own DB; Gateway/Eureka/Config; shared FastAPI GET `/health`. This first skeleton was separately mentioned by professor for a checkpoint, but never claim full implementation from it.
3. First complete chain: owner creates plot → weather → crop → water estimate → saved record → journal via plan event.
4. Seasonal scenarios & storage-vs-turn supply; record event back to MS5; anomaly comparison.
5. Add pretrained image inference only after licensing, validation and CPU/RAM performance tests; existing functional workflows never depend on model availability.
6. Docker Compose and end-to-end user demo; document all commands and results from actual team environment, Swagger endpoints, README, task tracker, commits.

## 9. Approval checklist (still pending)

- Teacher approves six Spring Boot services + one shared FastAPI, without/with a shared advanced DB.
- Teacher accepts soil + weather in MS2 and considered 'prediction' as historical climate scenarios rather than trained ML forecast.
- Teacher verifies that photo AI is optional to irrigation decision but integrated as an advanced technology.
- Current repository and actual workshop versions reviewed before coding.
- Real crop sources and locally plausible planting choices verified.
- Team explicitly maps six member names to six services and gives shared duties owner/reviewer.

### Source links for verification (official)
- Official user-uploaded Mini-project PPTX and Module Sheet DOCX (in this ChatGPT project).
- Spring Cloud compatibility: https://spring.io/projects/spring-cloud/
- Spring Cloud OpenFeign: https://docs.spring.io/spring-cloud-openfeign/reference/spring-cloud-openfeign.html
- Spring Config Server: https://docs.spring.io/spring-cloud-config/reference/server.html
- Gateway Discovery: https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/the-discoveryclient-route-definition-locator.html
- Spring JWT: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- RabbitMQ reliability: https://www.rabbitmq.com/docs/reliability
- Open-Meteo historical: https://open-meteo.com/en/docs/historical-weather-api
- SoilGrids availability: https://isric.org/explore/soilgrids
