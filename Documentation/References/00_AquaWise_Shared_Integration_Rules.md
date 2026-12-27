# AquaWise — Shared Integration Rules (file 00)

**Status: PROPOSAL. Not approved by the professor. Not implemented. No code was run.**
**Read this file together with your own handbook (01 to 07).**
**Sources read on 16 November 2026:** the official mini-project presentation, the official module sheet, and the team file "AquaWise Technical Architecture Proposal v1".

Status words used in all eight files:

| Word | Meaning |
|---|---|
| VERIFIED | The author opened the source and read it. |
| PROPOSED | It comes from the team proposal v1. Nobody approved it yet. |
| ASSUMED | The author chose a simple value so the guide can teach. The team may change it. |
| NEEDS TEACHER CONFIRMATION | Only the professor can decide. |
| TEACHING EXAMPLE | An invented number or name for learning. It is not a real result. |
| ILLUSTRATIVE / NOT EXECUTED | Example code or JSON. Nobody ran it. |

---

## 1. Confirmed requirements, current proposal, open points

**Confirmed by the official files (VERIFIED).**
The mini-project is a web application with a back end and a front end. Each student builds one Spring Boot microservice with its own database. The team uses Spring Cloud Gateway, Eureka, Spring Cloud Config, Keycloak, and Docker with Docker Compose. The front end calls the back end only through the Gateway. Session 4 is the design approval. The slide says: "No development before the design is approved." Session 10 is the final defense. The mini-project is 40% of the module grade. Each member is graded alone on their demo, defense and answers. The module sheet names these workshops: REST and Swagger, Eureka and Actuator, API Gateway, OpenFeign, RabbitMQ, Keycloak, Docker Compose.

**Important detail in the official deck (VERIFIED).**
The deck shows an example team of **four** students. In that example, a fifth microservice is shared by the team. The deck calls it "advanced technology (MongoDB / PostgreSQL)" and gives it its own database. The deck lists "H2 · MySQL" as databases for student services.

**Reported by the team (NOT VERIFIED by the author).**
The professor told the team of six: six Java Spring Boot services, plus services in a different technology such as Python FastAPI. A simple `GET /hello` may be allowed before approval. The author did not see this message.

**Current proposal (PROPOSED).**
Six Spring Boot services (MS1 to MS6) and one shared Python FastAPI service for leaf image screening with an existing model.

**Open (NEEDS TEACHER CONFIRMATION).** See section 12.

---

## 2. The one diagram

```mermaid
flowchart TB
    Farmer["Farmer Ahmed"] --> UI["Angular front end (team)"]
    UI -. "login (OIDC, PKCE)" .-> KC["Keycloak (team)"]
    UI -->|"REST + JWT, only /api/v1"| GW["Spring Cloud Gateway (team)"]

    subgraph Java["Six Spring Boot services, one database each"]
        S1["MS1 Farm and Plot (Student 1)"] --- D1[("farm_db, owned by MS1")]
        S2["MS2 Agro-Environment (Student 2)"] --- D2[("environment_db, owned by MS2")]
        S3["MS3 Crop Suitability and Seasons (Student 3)"] --- D3[("crop_db, owned by MS3")]
        S4["MS4 Water Demand Estimates (Student 4)"] --- D4[("water_estimate_db, owned by MS4")]
        S5["MS5 Seasonal Water Budget and Supply (Student 5)"] --- D5[("supply_db, owned by MS5")]
        S6["MS6 Irrigation Journal and Analytics (Student 6)"] --- D6[("journal_db, owned by MS6")]
    end

    GW --> S1
    GW --> S2
    GW --> S3
    GW --> S4
    GW --> S5
    GW --> S6

    S2 -->|"REST: owner check, location"| S1
    S3 -->|"REST: plot, owner, location"| S1
    S3 -->|"REST: soil and climate"| S2
    S4 -->|"REST: area, efficiency"| S1
    S4 -->|"REST: ET0 and climate"| S2
    S4 -->|"REST: planting and Kc"| S3
    S5 -->|"REST: farm owner check"| S1
    S5 -->|"REST: seasonal estimate"| S4
    S6 -->|"REST: plot owner check"| S1
    S6 -->|"REST: weather context"| S2
    S6 -->|"REST: leaf image"| PY["Shared Python FastAPI, existing model (team)"]

    S2 -->|"HTTPS"| OM["Open-Meteo (external)"]

    S4 -->|"water.plan.created / water.plan.revised"| MQ["RabbitMQ"]
    S6 -->|"irrigation.recorded"| MQ
    MQ -->|"plan events, record events"| S5
    MQ -->|"plan events"| S6

    subgraph Platform["Shared platform (team)"]
        EU["Eureka"]
        CF["Config Server"]
    end

    GW -. "finds services" .-> EU
    GW -. "reads settings" .-> CF
    Java -. "each service registers" .-> EU
    Java -. "each service reads settings" .-> CF
    Java -. "each service gets public keys" .-> KC
```

How to read it:

- A solid arrow is a real request or a real event.
- A dotted arrow is setup. No farmer request passes through Eureka, Config Server or Keycloak.
- Docker Compose starts all the boxes (not Open-Meteo). It is a tool, not a box.
- No arrow goes back. MS1 calls nobody. So there is no circle of calls.

---

## 3. REST calls between services (synchronous)

"Synchronous" means: the caller waits for the answer before it continues.

| Caller | Receiver | What the caller needs | Why it must wait | If the receiver is down |
|---|---|---|---|---|
| MS2 | MS1 | Is this user the owner of the plot? Where is the plot? | Soil data is private. | MS2 refuses with 503. No soil is shown or changed. |
| MS3 | MS1 | Plot, owner, location | A crop assessment is about one real plot. | 503. No assessment. |
| MS3 | MS2 | Soil and climate for the plot | Checks need this data. | The check result is UNKNOWN. The assessment is still returned. |
| MS4 | MS1 | Area, efficiency | The formula needs the area. | 503. No estimate is saved. |
| MS4 | MS2 | Daily ET0, rain; monthly climate | The formula needs ET0. | 503. No estimate is saved. |
| MS4 | MS3 | Planting and daily Kc | The formula needs Kc. | 503. No estimate is saved. |
| MS5 | MS1 | Is this user the owner of the farm? | Water sources are private. | 503. Nothing is created. |
| MS5 | MS4 | Seasonal estimate for low, typical, high | Only MS4 may compute water demand. | The budget shows "scenario unavailable". MS5 never computes it alone. |
| MS6 | MS1 | Is this user the owner of the plot? | Records are private. | 503. The record is not created. |
| MS6 | MS2 | Weather of past days | Context for an unusual day. | The comparison is shown without weather context. |
| MS6 | Python | Class of a leaf image | The farmer waits for the result. | Only the leaf feature says "unavailable". |

Rules for all REST calls:

1. The caller forwards the user's token (JWT). It never sends a user ID as a parameter.
2. Use the workshop tool for calls (OpenFeign, Workshop 4 in the module sheet, VERIFIED).
3. Set a timeout. ASSUMED: 3 seconds connect, 5 seconds read.
4. Paths that start with `/internal/` are for services only. The Gateway has no route to them.

---

## 4. Events (asynchronous)

"Asynchronous" means: the sender says "this happened" and does not wait.

| Event | Routing key | Publisher | Consumers | Queue names (PROPOSED) |
|---|---|---|---|---|
| `WaterPlanCreated` | `water.plan.created` | MS4 | MS5, MS6 | `ms5.water-plan`, `ms6.water-plan` |
| `WaterPlanRevised` | `water.plan.revised` | MS4 | MS5, MS6 | same two queues |
| `IrrigationRecorded` | `irrigation.recorded` | MS6 | MS5 | `ms5.irrigation-recorded` |

One topic exchange for all: `aquawise.events` (PROPOSED). `schemaVersion` is `1` for all three.

**Naming.** The proposal v1 uses the routing keys above and the type name `WaterPlanCreated`. This file keeps both: the routing key is the address on RabbitMQ, the `eventType` is the name inside the JSON. No other names are allowed.

### 4.1 Water plan event (ILLUSTRATIVE / NOT EXECUTED)

```json
{
  "eventId": "0d9f6c1e-0000-4000-8000-000000000001",
  "eventType": "WaterPlanCreated",
  "schemaVersion": 1,
  "occurredAt": "2027-07-04T18:02:05Z",
  "producer": "ms4-water-demand",
  "planId": "3f6a0000-0000-4000-8000-000000000041",
  "revision": 1,
  "ownerSub": "user-id-from-the-checked-token",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "days": [
    { "date": "2027-07-05", "cropUseM3": 34.5, "grossM3": 38.33 },
    { "date": "2027-07-06", "cropUseM3": 34.5, "grossM3": 38.33 }
  ]
}
```

- The real message has one line per day of the plan. A weekly total alone is forbidden.
- `grossM3` is `null` when the farmer did not declare an efficiency.
- **Recommended addition to v1:** `cropUseM3` and `plantingId`. Reason: consumers still have a number when `grossM3` is unknown.

### 4.2 Irrigation recorded event (ILLUSTRATIVE / NOT EXECUTED)

```json
{
  "eventId": "5a1b0000-0000-4000-8000-000000000002",
  "eventType": "IrrigationRecorded",
  "schemaVersion": 1,
  "occurredAt": "2027-07-05T17:40:00Z",
  "producer": "ms6-irrigation-journal",
  "recordId": "aa010000-0000-4000-8000-000000000099",
  "ownerSub": "user-id-from-the-checked-token",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "date": "2027-07-05",
  "volumeM3": 36.0,
  "volumeKind": "ESTIMATED"
}
```

- `volumeM3` is `null` and `volumeKind` is `UNKNOWN` when the farmer knows only the hours.

### 4.3 Rules for every consumer

1. Save the `eventId` in a table with a unique rule. Save it in the same database transaction as your own rows.
2. If the `eventId` is already there, do nothing and confirm the message.
3. For plan events, keep only the highest `revision` for one `planId`. Ignore older ones.
4. Confirm ("ack") the message only after your data is saved.
5. Never say "exactly once". RabbitMQ can deliver a message again (VERIFIED, RabbitMQ reliability guide).
6. Never say the database save and the publish are one atomic step. They are two steps.

---

## 5. One contract for IDs, units, time, owner, labels and errors

### 5.1 IDs and time

| Topic | Rule |
|---|---|
| IDs | UUID text, for example `c41d0000-0000-4000-8000-000000000007`. |
| A day | Local date in Tunisia, zone `Africa/Tunis`, format `2027-07-05`. |
| A moment | UTC time, format `2027-07-04T18:02:05Z`. |
| Rounding | Store full numbers. Round only on the screen. Add first, round after. |

### 5.2 Units (the field name ends with the unit)

| Quantity | Unit | Field name |
|---|---|---|
| Area | square metre | `areaM2` |
| Reference evapotranspiration | millimetre | `et0Mm` |
| Crop evapotranspiration | millimetre | `etcMm` |
| Rain | millimetre | `rainMm` |
| Water volume for the crop | cubic metre | `cropUseM3` |
| Water volume to apply | cubic metre | `grossM3` |
| Other volume | cubic metre | `volumeM3` |
| Flow | litre per second | `flowLps` |
| Duration | minute | `durationMin` |
| Efficiency | number from 0 to 1 | `efficiencyFraction` |
| Temperature | degree Celsius | `temperatureC` |
| Soil acidity | pH number | `ph` |

### 5.3 Labels that say where a number comes from

Every number shown to the farmer has one label, in a field that ends with `Kind`.

| Label | Meaning | Example |
|---|---|---|
| `DECLARED` | The farmer typed it. Nobody checked it. | area, flow, soil pH, a delivery |
| `FORECAST` | A weather provider predicts it for the next days. | ET0 for next week |
| `ESTIMATED` | Our formula computed it from other values. | `etcMm`, `grossM3` |
| `SCENARIO` | Built from past years. It is not a prediction. | low, typical, high month |
| `UNKNOWN` | We cannot give a number. | volume when flow is missing |

- **Never use the word "measured".** The project has no instrument.
- **UNKNOWN is not zero.** Unknown is `null` in JSON with the label `UNKNOWN`. Zero means "we know it is zero".
- Saved demo data carries `"demoData": true`. (v1 calls this the `DEMO_DATA` label. This file makes it a true/false field so that the five labels stay simple.)

### 5.4 Owner check

- The owner ID is the `sub` value inside the checked JWT. It is called `ownerSub`.
- A service never reads the owner from the request body or from a parameter.
- MVP: one farm has one owner. No workers, no invitations, no sharing.
- Keycloak answers "who are you?" (authentication). MS1 answers "is this farm yours?" (authorization).
- Copies made from events keep the `ownerSub` of the event. In the MVP an owner never changes, so the copy stays true. If sharing is added later, this rule must change.

### 5.5 Errors

One error body for all services (PROPOSED):

```json
{ "code": "PLOT_NOT_OWNED", "message": "This plot belongs to another user.", "missing": [] }
```

| Status | When |
|---|---|
| 400 | The JSON is wrong (bad type, negative area). |
| 401 | No token, or a bad token. |
| 403 | The token is good, but the data belongs to another user. |
| 404 | The ID does not exist. |
| 409 | The action conflicts with existing data. |
| 422 | The JSON is correct, but data needed for the business rule is missing. `missing` lists it. |
| 503 | Another service or provider did not answer. |

---

## 6. Gateway routes (PROPOSED)

| Path | Goes to |
|---|---|
| `/api/v1/farms/**`, `/api/v1/plots/**` | MS1 |
| `/api/v1/environment/**`, `/api/v1/climate/**` | MS2 |
| `/api/v1/crops/**`, `/api/v1/crop-assessments/**`, `/api/v1/plantings/**` | MS3 |
| `/api/v1/water-estimates/**` | MS4 |
| `/api/v1/water-sources/**`, `/api/v1/water-deliveries/**`, `/api/v1/storage-readings/**`, `/api/v1/water-supply-status/**`, `/api/v1/seasonal-water-budget/**` | MS5 |
| `/api/v1/irrigation-records/**`, `/api/v1/irrigation-analytics/**`, `/api/v1/leaf-checks/**` | MS6 |

> **Architecture decision needed (Gateway).** Spring Cloud Gateway can create routes automatically from Eureka. The default pattern is `/serviceId/**` (VERIFIED, Gateway documentation). With that setting, a path like `/ms1-farm-plot/internal/...` would be reachable from outside. **Minimum correction:** write the routes by hand as in the table. Do not turn on the automatic routes.

Proposed service names in Eureka: `ms1-farm-plot`, `ms2-agro-environment`, `ms3-crop-suitability`, `ms4-water-demand`, `ms5-water-budget`, `ms6-irrigation-journal`, `shared-leaf-screening`.

---

## 7. Changes this file recommends to proposal v1

The handbooks keep the six service jobs of v1. These small additions are needed so that the parts fit. Each is PROPOSED and needs a team decision.

| # | Gap in v1 | Minimum addition | Affects |
|---|---|---|---|
| 1 | No endpoint gives daily ET0 to MS4. | `GET /internal/weather/daily?lat=&lon=&from=&to=` in MS2 | MS2, MS4 |
| 2 | "Plan" has no endpoint. Events speak of plans. | A saved week estimate **is** a plan. The answer of `POST /api/v1/water-estimates/week` contains `planId` and `revision`. | MS4, MS5, MS6 |
| 3 | The event has only `grossM3`. Efficiency is optional. | Add `cropUseM3` and `plantingId` to the event. | MS4, MS5, MS6 |
| 4 | MS5 must check a farm owner. v1 names only a plot check. | `GET /internal/farms/{farmId}/access` in MS1 | MS1, MS5 |
| 5 | A delivery can be created, but not marked as received. Storage readings have no endpoint. | `PATCH /api/v1/water-deliveries/{id}/received` and `POST /api/v1/storage-readings` in MS5 | MS5 |
| 6 | Plan copies in MS5 have no screen. | `GET /api/v1/water-supply-status?farmId=` in MS5 | MS5 |
| 7 | MS5 asks a budget by `plantingId`, but MS5 does not call MS3. | The seasonal answer of MS4 contains `farmId` and `plotId`. MS5 reads them there. | MS4, MS5 |
| 8 | The farmer cannot list crops or records. | `GET /api/v1/crops` (MS3), `GET /api/v1/irrigation-records` (MS6) | MS3, MS6 |

---

## 8. MVP and optional features

| Feature | Level | Source of truth |
|---|---|---|
| Login, farm, two plots, owner check | MVP | MS1 |
| Weather with source and time; declared soil | MVP | MS2 |
| Historical climate (low, typical, high) | MVP | MS2 |
| Two crops, three checks, planting, Kc by day | MVP | MS3 |
| Day and week water estimate; plan event with daily values | MVP | MS4 |
| Water source, deliveries, lateness; plan copies | MVP | MS5 |
| Irrigation record, record event, plan versus record | MVP | MS6 |
| One real Java to Python call | MVP (NEEDS TEACHER CONFIRMATION for its content) | MS6 and Python |
| Seasonal budget (MS5 asks MS4) | Second step | MS5, MS4 |
| Storage projection | Second step | MS5 |
| Weather context for unusual days | Second step | MS6, MS2 |
| Automatic soil map (SoilGrids) | Optional test only. Its simple API is paused (VERIFIED, ISRIC page). | MS2 |

Not in the MVP, and never described as required: MongoDB, worker roles, field sensors, satellite soil values, photo diagnosis, model training, a six-month weather forecast.

**How a change is made.** (1) The owner writes a short proposal. (2) The team decides. (3) The professor signs off if the change touches scope or stack. (4) This file gets a new version number and date. Nobody changes a shared contract alone.

---

## 9. Workload table (honest, not equal)

Sizes are relative guesses by the author (S small, M medium, L large). No hours are promised.

| Owner | Service work | Size | Shared task (owner to assign) |
|---|---|---|---|
| Student 1 | MS1: farms, plots, owner check, two internal checks | S to M | Keycloak and Gateway security: owner to assign |
| Student 2 | MS2: provider calls, stale rules, private soil, climate summary | M | Open-Meteo fixtures and soil source test: owner to assign |
| Student 3 | MS3: crop data, three checks, plantings, Kc series | M | Eureka and Config Server: owner to assign |
| Student 4 | MS4: formula, three callers, week and season, event publisher | L | Units and contract steward: owner to assign |
| Student 5 | MS5: sources, deliveries, two consumers, budget, call to MS4 | L | Review of event consumers: owner to assign |
| Student 6 | MS6: records, consumer, publisher, analytics, leaf proxy | L | Docker Compose: owner to assign |
| Team | Python service, Angular front end, README, task board | M | Each part: owner to assign, reviewer to assign |

Warning: MS4, MS5 and MS6 are heavier than MS1. Give shared tasks first to the owners of lighter services. Agree this in the team.

---

## 10. Joint demo story and integration tests

**Demo story (all numbers are TEACHING EXAMPLES).**

1. Ahmed logs in. He creates the farm "Ferme Ahmed" near Kairouan and Plot A (5,000 m²).
2. He opens the environment page: weather with source and time. He types soil pH 8.1.
3. He asks for crop options. Tomato: planting window PASS, season temperature WARNING (some months are outside the best range), soil pH WARNING ("global table; not a local judgment").
4. He confirms tomato, planted on 20 April 2027.
5. He asks the estimate for 5 to 11 July: 38.33 m³ gross per day, 268.3 m³ for the week.
6. The supply page shows his basin and a delivery expected on 8 July.
7. He records 120 minutes at 5 L/s: 36 m³. The journal shows plan and record side by side.
8. He uploads a leaf photo. The answer is a possible class or "uncertain".

**Integration tests (to run by the team; NOT EXECUTED yet).**

| ID | Action | Expected |
|---|---|---|
| IT1 | Steps 1 to 5 through the Gateway | A plan with 7 daily values is saved. |
| IT2 | After IT1, read MS5 and MS6 copies | Both have the 7 days of the plan. |
| IT3 | Send the same plan event again | Copies do not change. |
| IT4 | Step 7 | MS5 shows 36 m³ recorded on 5 July, not 36 + 38.33. |
| IT5 (failure) | Stop MS2. Ask a new estimate. | 503 with a clear message. No number is invented. Old plans can still be read. |
| IT6 (security) | A second user asks for Ahmed's plot, soil, plan, supply and records | 403 each time. |
| IT7 | Call a path with `/internal/` through the Gateway | 404. |

---

## 11. Frozen contract checklist (agree before anyone codes)

- [ ] The six service jobs in section 2.
- [ ] The REST table in section 3 and each endpoint in the handbooks.
- [ ] The two event JSON shapes in section 4.
- [ ] IDs, dates, units, labels and errors in section 5.
- [ ] The Gateway routes in section 6.
- [ ] The eight additions in section 7 (accept or reject each).
- [ ] Who owns which service and which shared task.

**A service owner never reads or changes another service's database.** If you need data, ask the owner for an endpoint or an event.

---

## 12. Blockers that need the professor

1. **Shared service and its database.** The official deck's shared microservice is "advanced technology (MongoDB / PostgreSQL)" with its own database. The proposal's shared service is Python without a database. Is that accepted? A possible bridge: the Python service keeps a small PostgreSQL table of screening results (no images).
2. **How many different-technology services** does a team of six need?
3. **Databases of the six services.** The deck lists H2 and MySQL. The proposal uses six MySQL databases on one server. Is one server accepted?
4. **Versions.** Which Spring Boot and Spring Cloud versions do the workshops use? The public course page names none (VERIFIED on 14 November 2026).
5. **Scope.** Does the professor accept: soil and weather in one service; "prediction" as scenarios from past years; the leaf photo as an optional extra?
6. **Before approval.** Is `GET /hello` in each service allowed before the design is approved?

---

## 13. Sources

| Source | Status |
|---|---|
| `Presentation_MiniProject_AWD_2026_2027_EN.pptx` (13 slides) | VERIFIED, read in full |
| `Module_Sheet_Distributed_Web_Applications_2026-2027_4th_EN.docx` | VERIFIED, read in full |
| `AquaWise_Architecture_Proposed_v1(1).md` | Read in full. It is a PROPOSAL. |
| The professor's messages to the team | NOT SEEN |
| The team repository | NOT SEEN |
| Spring Cloud versions table, https://spring.io/projects/spring-cloud/ | VERIFIED on 14 November 2026 |
| Gateway routes from discovery, https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/the-discoveryclient-route-definition-locator.html | VERIFIED |
| Config Server, https://docs.spring.io/spring-cloud-config/reference/server.html | VERIFIED (server part) |
| JWT in Spring Security, https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html | VERIFIED on 14 November 2026 |
| OpenFeign, https://docs.spring.io/spring-cloud-openfeign/reference/spring-cloud-openfeign.html | VERIFIED on 14 November 2026 |
| RabbitMQ reliability, https://www.rabbitmq.com/docs/reliability | VERIFIED |
| Open-Meteo history, https://open-meteo.com/en/docs/historical-weather-api | VERIFIED |
| SoilGrids, https://isric.org/explore/soilgrids | VERIFIED |
| FAO-56 crop coefficients, https://www.fao.org/4/x0490e/x0490e0b.htm | VERIFIED on 14 November 2026 |

**These eight files are a proposed training and implementation plan. They are not deployed code and not test results.**

## 14. Chapter check of the seven handbooks

Built by a script that looks for the 20 chapter titles, the self-test and the answer key in each file.

| File | Owner | Words | Chapters found |
|---|---|---|---|
| `01_MS1_Farm_and_Plot_Student_Handbook.md` | Student 1 | 5644 | 20 of 20 |
| `02_MS2_Agro_Environment_Student_Handbook.md` | Student 2 | 6139 | 20 of 20 |
| `03_MS3_Crop_Suitability_and_Seasons_Student_Handbook.md` | Student 3 | 6295 | 20 of 20 |
| `04_MS4_Water_Demand_Estimates_Student_Handbook.md` | Student 4 | 6549 | 20 of 20 |
| `05_MS5_Seasonal_Water_Budget_and_Supply_Student_Handbook.md` | Student 5 | 6687 | 20 of 20 |
| `06_MS6_Irrigation_Journal_and_Analytics_Student_Handbook.md` | Student 6 | 6377 | 20 of 20 |
| `07_SHARED_Python_Plant_Disease_Screening_Handbook.md` | Team / owner to assign | 6175 | 20 of 20 |
