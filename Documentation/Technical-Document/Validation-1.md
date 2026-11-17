# AquaWise Tunisia Session 4 Technical Design

17 November 2026

This document presents the revised six-service design for Validation 1. It covers the farmer workflow, domain boundaries, data ownership, REST and event contracts, technical choices, task allocation and the planned demonstration. The team has adopted the new business breakdown; professor approval and several contract decisions remain pending. Implementation is limited to application initialization and the existing hello status demo.

## Evidence and status

PROPOSED describes a design that still needs implementation and approval. IMPLEMENTED means a file or executable behavior exists. VERIFIED requires a recorded test or inspected official source. NEEDS PROFESSOR CONFIRMATION identifies decisions that only the instructor can settle. Reference-author verification claims are not current execution evidence.

The official sources are AWD_Required_Deliverables.pdf, Validation1_Evaluation_Grid.pdf and Presentation_MiniProject_AWD_2026_2027_EN.pptx, copied unchanged to Documentation/References. The nine supplied architecture/handbook files define the team proposal. Their exact hashes and source paths are recorded in MANIFEST.json. No official module sheet was located. The handbooks' claims about its workshops have not been independently verified here.

## Topic actors and scope

The farmer is the single farm owner in the MVP. The farmer registers plots, declares irrigation setup and optional soil information, reviews weather and crop suitability checks, confirms a planting, requests reference water demand, declares water sources/deliveries and records irrigation. Keycloak handles identity and passwords. No worker, manager, invitation or shared-farm model is adopted.

The main journey starts with a farm and two plots. MS2 supplies sourced environmental context; MS3 offers explainable checks and stores the selected planting; MS4 estimates daily and weekly crop demand; MS5 compares seasonal scenarios with declared supply; MS6 records irrigation and shows differences. Optional leaf screening through MS6 is proposed after scope and model approval.

All quantities in teaching examples are illustrative. The project has no sensors. Declared records, model estimates, forecasts and historical scenarios carry distinct provenance. A demand estimate cannot determine exact pumping decisions. No savings, root-cause or disease-diagnosis claim is made.

The global UML use case diagram is Documentation/Diagrams/15-global-use-cases.svg, with editable PlantUML source. It covers sign-in, all six farmer workflows, optional storage/seasonal scenarios and optional leaf screening. Keycloak and Open-Meteo are supporting actors. Authenticated ownership is a precondition for private use cases. The farmer workflow diagram remains a complementary activity view.

## Overall architecture and technology choices

Angular will call protected business APIs through Spring Cloud Gateway. Keycloak issues JWTs and each Java service validates them. Eureka supplies discovery and Config Server centralizes configuration. OpenFeign is the proposed synchronous client; RabbitMQ distributes saved plan and record events. Docker Compose will provide a deployment environment. These platform components are documented and remain unimplemented.

Each Java service owns an independent MySQL database and credentials. MySQL supports the relational local ownership constraints and atomic updates needed by event consumers. Six databases on one instance are proposed, subject to acceptance. No service reads another service's database. The shared Python screening service is stateless in the proposal; the official deck's advanced shared database requirement remains an open decision.

The retained skeleton uses Java 21, Maven 3.9 or later and Spring Boot 4.0.9. Angular 21 uses Node.js 24 for the local demo. Future Spring Cloud and Swagger versions require workshop compatibility checks. Runtime version retention does not imply professor approval of the stack versions.

The embedded architecture overview uses the adopted six-service design. The supplied illustration at Documentation/Diagrams/01-global-architecture.png is preserved unchanged. Its MS2-MS5 labels, MS6 MongoDB choice, all-service RabbitMQ links and Gateway/Python routing differ from this proposal. During the defense, use the report overview to explain the adopted design and disclose these differences. The full-size overview is Documentation/Diagrams/01-architecture.svg, with its editable Mermaid source alongside it. Open the SVG separately and zoom to inspect connections. Its service and database links denote the proposed runtime. Current hello calls bypass the proposed Gateway through the Angular development proxy. Python has process health only; there is no model inference or new MS6 HTTP integration.

## Service ownership and data model

### MS1 Farm & Plot Management

Farm and plot register with one owner from JWT; no password handling. Database farm_db is proposed. MS2–MS6 request plot or farm facts and owner checks. No outgoing business calls. No events; owner checks need an immediate reply. Callers fail closed when ownership cannot be checked.

| Proposed class | Persistence role | Relevant fields and types |
| --- | --- | --- |
| Farm | entity | UUID id, String ownerSub, String name, Decimal latitude, Decimal longitude, Decimal areaM2_optional, Instant createdAt |
| Plot | entity | UUID id, UUID farmId, String name, Decimal areaM2, Decimal latitude_optional, Decimal longitude_optional, IrrigationMethod irrigationMethod_optional, Decimal efficiencyFraction_optional, DataKind efficiencyKind, Decimal flowLps_optional, Boolean archived |

Class diagram 02-farm-plot-service.svg is available in Documentation/Diagrams with its Mermaid source. Fields marked optional are nullable. Cross-service IDs are UUID references, with no database relationships across services. The current Java implementation contains FarmPlotApplication, Controller and an application health test. No domain entity, repository, database connection or business API is implemented.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `POST /api/v1/farms` | Create a farm for the logged-in user | Front end | 201 | 400, 401 |
| `GET /api/v1/farms` | List my farms | Front end | 200 | 401 |
| `POST /api/v1/farms/{farmId}/plots` | Add a plot to my farm | Front end | 201 | 400, 401, 403, 404, 409 |
| `GET /api/v1/plots/{plotId}` | Plot area, location, irrigation setup | Front end, MS3, MS4 | 200 | 401, 403, 404 |
| `PUT /api/v1/plots/{plotId}/irrigation-setup` | Set method, efficiency, flow | Front end | 200 | 400, 401, 403, 404 |
| `GET /internal/plots/{plotId}/access` | "May this user use this plot?" plus location | MS2, MS3, MS6 | 200 | 401, 403, 404 |
| `GET /internal/farms/{farmId}/access` | "May this user use this farm?" | MS5 | 200 | 401, 403, 404 |

Complete request/response examples, error cases, event behavior and proposed acceptance tests are in Documentation/API-Contracts/farm-plot-service.md, derived from 01_MS1_Farm_and_Plot_Student_Handbook.md. Those acceptance tests have not been executed.

### MS2 Agro-Environment

Weather and historical climate context, private declared soil and provenance. Database environment_db is proposed. MS3 requests soil/climate; MS4 requests ET0; MS6 may request past context. MS1 owner check and external Open-Meteo. No events; required context is read synchronously. MS1 down blocks private soil; provider outage permits only bounded-age labeled cache.

| Proposed class | Persistence role | Relevant fields and types |
| --- | --- | --- |
| WeatherSnapshot | entity | UUID id, Decimal latitude, Decimal longitude, LocalDate date, Decimal et0Mm_optional, Decimal rainMm_optional, Decimal temperatureC_optional, DataKind dataKind, String provider, Instant fetchedAt, Boolean demoData |
| ClimateHistoricalSummary | entity | Decimal latitude, Decimal longitude, Integer month, Decimal et0LowMm, Decimal et0TypicalMm, Decimal et0HighMm, Decimal rainLowMm, Decimal rainTypicalMm, Decimal rainHighMm, Decimal temperatureTypicalC, Integer fromYear, Integer toYear, String provider, Instant computedAt |
| SoilObservation | entity | UUID id, UUID plotId, String ownerSub, Decimal ph_optional, SoilTexture texture_optional, LocalDate observedOn_optional, String sourceNote_optional |
| SoilMapEstimate | optional_entity | UUID plotId, Decimal ph_optional, SoilTexture texture_optional, String provider, Instant fetchedAt |

Class diagram 03-agro-environment-service.svg is available in Documentation/Diagrams with its Mermaid source. Fields marked optional are nullable. Cross-service IDs are UUID references, with no database relationships across services. The current Java implementation contains AgroEnvironmentApplication, Controller and an application health test. No domain entity, repository, database connection or business API is implemented.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `GET /api/v1/environment/plots/{plotId}` | Soil, weather and climate summary of one plot, with sources and missing fields | Front end, MS3 | 200 | 401, 403, 404, 503 |
| `PUT /api/v1/environment/plots/{plotId}/soil` | Save declared soil values | Front end | 200 | 400, 401, 403, 404, 503 |
| `GET /api/v1/climate/historical?lat=&lon=&from=&to=` | Monthly low, typical, high of past years | Front end, MS4 | 200 | 400, 401, 503 |
| `GET /internal/weather/daily?lat=&lon=&from=&to=` | Daily ET0, rain, temperature for a list of days | MS4, MS6 | 200 | 400, 401, 503 |

Complete request/response examples, error cases, event behavior and proposed acceptance tests are in Documentation/API-Contracts/agro-environment-service.md, derived from 02_MS2_Agro_Environment_Student_Handbook.md. Those acceptance tests have not been executed.

### MS3 Crop Suitability & Seasons

Explainable crop checks and planting selection, with daily Kc from versioned references. Database crop_db is proposed. MS4 requests planting IDs and daily Kc. MS1 owner/plot check and MS2 environment. No events; MS4 needs Kc before calculation. MS1 down gives 503; missing MS2 context yields UNKNOWN checks.

| Proposed class | Persistence role | Relevant fields and types |
| --- | --- | --- |
| CropProfile | entity | String code, String name, IntegerList plantingMonths, Integer stageIniDays, Integer stageDevDays, Integer stageMidDays, Integer stageLateDays, Decimal kcIni, Decimal kcMid, Decimal kcEnd, Decimal tempOptMinC_optional, Decimal tempOptMaxC_optional, Decimal tempAbsMinC_optional, Decimal tempAbsMaxC_optional, Decimal phAbsMin_optional, Decimal phAbsMax_optional, String sourceKc, String sourceStages, String sourceEcology, String localNote_optional, Integer version |
| CropAssessment | entity | UUID id, UUID plotId, String ownerSub, String cropCode, LocalDate plantingDate, CheckResultList checks, Integer profileVersion, Instant createdAt |
| Planting | entity | UUID id, UUID plotId, UUID farmId, String ownerSub, String cropCode, LocalDate plantingDate, PlantingStatus status, Integer profileVersion |
| CheckResult | value | String name, CheckStatus result, String reason, String source |

Class diagram 04-crop-suitability-service.svg is available in Documentation/Diagrams with its Mermaid source. Fields marked optional are nullable. Cross-service IDs are UUID references, with no database relationships across services. The current Java implementation contains CropSuitabilityApplication, Controller and an application health test. No domain entity, repository, database connection or business API is implemented.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `GET /api/v1/crops` | List the supported crops with their sources | Front end | 200 | 401 |
| `POST /api/v1/crop-assessments` | Run the three checks for one or more crops on a plot | Front end | 201 | 400, 401, 403, 404, 503 |
| `POST /api/v1/plantings` | Confirm a crop and a planting date for a plot | Front end | 201 | 400, 401, 403, 404, 409, 503 |
| `GET /api/v1/plantings?plotId=` | My plantings on a plot | Front end | 200 | 401, 403 |
| `GET /internal/plantings/{id}/kc?from=&to=` | Kc for each day between two dates | MS4 | 200 | 401, 403, 404, 422 |

Complete request/response examples, error cases, event behavior and proposed acceptance tests are in Documentation/API-Contracts/crop-suitability-service.md, derived from 03_MS3_Crop_Suitability_and_Seasons_Student_Handbook.md. Those acceptance tests have not been executed.

### MS4 Water Demand Estimates

Reference crop-water demand using ETc, area and optional efficiency. Database water_estimate_db is proposed. MS5 requests seasonal estimates; the frontend requests saved week plans. MS1 area/efficiency, MS2 ET0 and MS3 Kc. Publishes WaterPlanCreated and WaterPlanRevised with daily values to MS5/MS6. Missing input gives 422; dependency down gives 503 and no finalized estimate.

| Proposed class | Persistence role | Relevant fields and types |
| --- | --- | --- |
| WeekEstimate | entity | UUID id, Integer revision, UUID plantingId, UUID plotId, UUID farmId, String ownerSub, LocalDate startDate, LocalDate endDate, Decimal areaM2, Decimal efficiencyFraction_optional, Integer cropProfileVersion, String weatherProvider, Instant weatherFetchedAt, Boolean weatherStale, String methodVersion, Boolean published, Instant createdAt |
| DailyEstimate | entity | UUID planId, Integer revision, LocalDate date, Decimal et0Mm, Decimal kc, Decimal rainMm, Decimal etcMm, Decimal cropUseM3, Decimal grossM3_optional |
| SeasonalEstimate | entity | UUID id, UUID plantingId, UUID plotId, UUID farmId, String ownerSub, ClimateScenario scenario, YearMonth month, Decimal et0Mm, Decimal meanKc, Decimal etcMm, Decimal cropUseM3, Decimal grossM3_optional, String methodVersion, Instant createdAt |

Class diagram 05-water-demand-service.svg is available in Documentation/Diagrams with its Mermaid source. Fields marked optional are nullable. Cross-service IDs are UUID references, with no database relationships across services. The current Java implementation contains WaterDemandApplication, Controller and an application health test. No domain entity, repository, database connection or business API is implemented.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `POST /api/v1/water-estimates/week` | Compute, save and publish a plan for 1 to 7 days | Front end | 201 | 400, 401, 403, 404, 422, 503 |
| `GET /api/v1/water-estimates/week/{planId}` | Read a saved plan with its inputs | Front end | 200 | 401, 403, 404 |
| `POST /internal/water-estimates/season` | Compute one seasonal scenario for a planting | MS5 | 200 | 400, 401, 403, 404, 422, 503 |

Complete request/response examples, error cases, event behavior and proposed acceptance tests are in Documentation/API-Contracts/water-demand-service.md, derived from 04_MS4_Water_Demand_Estimates_Student_Handbook.md. Those acceptance tests have not been executed.

### MS5 Seasonal Water Budget & Supply

Declared water sources and deliveries, historical seasonal scenarios and conditional storage projection. Database supply_db is proposed. Frontend reads supply status and scenarios. MS1 farm owner check and MS4 seasonal values. Consumes plan events and IrrigationRecorded; publishes no event. Owner dependency down gives 503; missing scenario stays explicitly unavailable.

| Proposed class | Persistence role | Relevant fields and types |
| --- | --- | --- |
| WaterSource | entity | UUID id, UUID farmId, String ownerSub, String name, Boolean hasStorage, Decimal capacityM3_optional, Decimal flowLps_optional |
| Delivery | entity | UUID id, UUID sourceId, LocalDate expectedDate, Decimal expectedVolumeM3_optional, LocalDate receivedDate_optional, Decimal receivedVolumeM3_optional, Decimal durationMin_optional, Decimal flowLps_optional, DataKind volumeKind |
| StorageReading | entity | UUID id, UUID sourceId, Instant readAt, Decimal volumeM3 |
| PlanDayCopy | projection | UUID planId, Integer revision, UUID farmId, UUID plotId, String ownerSub, LocalDate date, Decimal cropUseM3, Decimal grossM3_optional |
| RecordedUseCopy | projection | UUID recordId, UUID farmId, UUID plotId, String ownerSub, LocalDate date, Decimal volumeM3_optional, DataKind volumeKind |
| ProcessedEvent | entity | UUID eventId_unique |
| ScenarioBudget | entity | UUID id, UUID plantingId, UUID farmId, String ownerSub, ScenarioMonthList scenarios, Instant createdAt |

Class diagram 06-water-budget-service.svg is available in Documentation/Diagrams with its Mermaid source. Fields marked optional are nullable. Cross-service IDs are UUID references, with no database relationships across services. The current Java implementation contains WaterBudgetApplication, Controller and an application health test. No domain entity, repository, database connection or business API is implemented.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `POST /api/v1/water-sources` | Declare the farm's source | Front end | 201 | 400, 401, 403, 409, 503 |
| `POST /api/v1/water-deliveries` | Enter an expected delivery | Front end | 201 | 400, 401, 403, 404 |
| `PATCH /api/v1/water-deliveries/{id}/received` | Confirm a delivery: date, and volume or duration and flow | Front end | 200 | 400, 401, 403, 404 |
| `POST /api/v1/storage-readings` | Enter a basin reading | Front end | 201 | 400, 401, 403, 404, 422 |
| `GET /api/v1/water-supply-status?farmId=` | Deliveries with lateness; stock projection if storage | Front end | 200 | 401, 403, 404 |
| `GET /api/v1/seasonal-water-budget?plantingId=&months=` | Low, typical, high demand by month, next to declared access | Front end | 200 | 400, 401, 403, 404, 503 |

Complete request/response examples, error cases, event behavior and proposed acceptance tests are in Documentation/API-Contracts/water-budget-service.md, derived from 05_MS5_Seasonal_Water_Budget_and_Supply_Student_Handbook.md. Those acceptance tests have not been executed.

### MS6 Irrigation Journal & Analytics

Declared irrigation journal, plan-versus-record differences and optional leaf-screening metadata. Database journal_db is proposed. Frontend creates and reads records, analytics and optional screening. MS1 plot owner check, optional MS2 context and proposed Python inference. Consumes plan events and publishes IrrigationRecorded to MS5. MS1 down blocks writes; Python down affects only screening; weather context is optional.

| Proposed class | Persistence role | Relevant fields and types |
| --- | --- | --- |
| IrrigationRecord | entity | UUID id, UUID plotId, UUID farmId, String ownerSub, LocalDate date, Decimal volumeM3_optional, Decimal durationMin_optional, Decimal flowLps_optional, DataKind volumeKind, String note_optional, Boolean published, Instant createdAt |
| PlanDayCopy | projection | UUID planId, Integer revision, UUID plotId, UUID farmId, String ownerSub, LocalDate date, Decimal cropUseM3, Decimal grossM3_optional |
| ProcessedEvent | entity | UUID eventId_unique |
| LeafCheck | optional_entity | UUID id, UUID plotId, String ownerSub, String cropCode, ScreeningStatus status, String topClass_optional, Decimal confidence_optional, String modelName, String modelVersion, Instant createdAt |
| DayComparison | calculated_DTO | LocalDate date, Decimal plannedGrossM3_optional, Decimal recordedM3_optional, Decimal differenceM3_optional, Decimal differencePercent_optional, String flag_optional, String cause_UNKNOWN |

Class diagram 07-irrigation-journal-service.svg is available in Documentation/Diagrams with its Mermaid source. Fields marked optional are nullable. Cross-service IDs are UUID references, with no database relationships across services. The current Java implementation contains IrrigationJournalApplication, Controller and an application health test. No domain entity, repository, database connection or business API is implemented.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `POST /api/v1/irrigation-records` | Save one irrigation; publish the event | Front end | 201 | 400, 401, 403, 404, 503 |
| `GET /api/v1/irrigation-records?plotId=&from=&to=` | My records | Front end | 200 | 401, 403 |
| `GET /api/v1/irrigation-analytics?plotId=&from=&to=` | Plan and record per day, with marks | Front end | 200 | 400, 401, 403 |
| `POST /api/v1/leaf-checks` | Upload a leaf photo; pass it to Python; show the answer | Front end | 201 | 400, 401, 403, 413, 415, 503 |

Complete request/response examples, error cases, event behavior and proposed acceptance tests are in Documentation/API-Contracts/irrigation-journal-service.md, derived from 06_MS6_Irrigation_Journal_and_Analytics_Student_Handbook.md. Those acceptance tests have not been executed.

## Relationships and database boundaries

Farm has zero or more Plots and each Plot belongs to exactly one Farm. CropProfile is referenced by CropAssessment and Planting. CropAssessment contains exactly three CheckResult values for planting window, season temperature and soil pH. No domain methods are specified in these conceptual class diagrams; proposed operations are described in the API contracts. Method placement and signatures require agreement before implementation. WeekEstimate owns one to seven DailyEstimate values per revision. WaterSource has zero or more Delivery and StorageReading rows. PlanDayCopy and RecordedUseCopy are service-local event projections. The same names in MS5 and MS6 denote independent local copies. ProcessedEvent has a unique eventId in each consumer's database. DayComparison is calculated output, with no persistent table. LeafCheck and SoilMapEstimate require optional-feature approval.

The ClimateHistoricalSummary natural key, plan revision storage, immutable crop profile versions and overlapping plan ordering need explicit decisions. There is no justified inheritance hierarchy. No REST dependency appears as a foreign-key relationship in a class diagram.

The class diagrams also show response and calculation dependencies. EnvironmentContext assembles the existing environment response from weather, historical climate, soil observations and optional soil-map data. SupplyStatus computes the existing supply response using sources, deliveries, storage readings and local plan/use copies. DayComparison depends on plan-day copies and irrigation records. These dashed arrows describe data usage. The two response helper classes are DTOs and introduce no persistent entity or business endpoint. Technical idempotency ledgers and independent optional features retain their separate purposes.

## REST communications and failure behavior

The proposed graph has no synchronous cycle. MS2 calls MS1. MS3 calls MS1 and MS2. MS4 calls MS1, MS2 and MS3. MS5 calls MS1 and MS4. MS6 calls MS1, optional MS2 and shared Python. MS1 calls no business service. Ownership checks are required before private reads and writes. Internal paths have no public Gateway routes, including routes created automatically from discovery.

Java callers forward the validated user's JWT. The shared rules' general forwarding sentence has an explicit exception from Python handbook 07: MS6 checks ownership first and sends only the image and cropCode to Python. Private network and service identity protection need a deployment decision. Proposed connect/read timeouts are 3/5 seconds and remain assumptions.

MS2 fails closed for private soil if MS1 is unavailable. A provider outage may use an explicitly stale snapshot within the proposed 24-hour bound; otherwise it returns 503. MS3 may return UNKNOWN environmental checks if MS2 is unavailable. MS4 returns 503 for required dependencies offline, or 422 with missing fields when required input is absent. It saves no finalized new plan in those cases. MS5 shows scenario unavailable if MS4 fails, but never calculates ETc itself. MS6 keeps journal comparison usable if optional weather or Python fails; ownership failure still blocks private operations.

## RabbitMQ communications

Use the proposed topic exchange aquawise.events. MS4 publishes WaterPlanCreated on water.plan.created and WaterPlanRevised on water.plan.revised. MS5 uses queue ms5.water-plan and MS6 uses ms6.water-plan. MS6 publishes IrrigationRecorded on irrigation.recorded, consumed by MS5 through ms5.irrigation-recorded. MS1, MS2, MS3 and Python publish and consume no MVP events.

A plan event carries eventId, eventType, schemaVersion 1, occurredAt, producer, planId, revision, ownerSub, farmId, plotId, plantingId and every daily date/cropUseM3/grossM3 value. An unknown efficiency leaves grossM3 null. A weekly sum alone is insufficient. A record event carries eventId/type/schema/time/producer, recordId, ownerSub, farmId, plotId, date, nullable volumeM3 and volumeKind. Exact illustrative JSON is in API-Contracts/events.md and source shared rules section 4.

Each consumer inserts the unique eventId and updates its read model in one local transaction, commits, and acknowledges afterward. Redelivery is possible. Duplicate IDs and old revisions are ignored. Save and publish are separate operations; a published flag and retry are proposed, with stable event identity needing a decision. Exactly-once delivery and automatic atomicity between MySQL and RabbitMQ are not assumed.

## Units calculations and provenance

IDs are UUID text. Dates use the Tunisia calendar with zone Africa/Tunis; timestamps are UTC. Fields name their units, including areaM2, et0Mm, etcMm, rainMm, cropUseM3, grossM3, volumeM3, flowLps, durationMin, efficiencyFraction and temperatureC. Unknown is null with UNKNOWN, never an invented zero. Labels include DECLARED, FORECAST, ESTIMATED, SCENARIO and UNKNOWN; demoData is a separate boolean. Preserve full precision for sums and round for display.

Only MS4 computes crop demand. The proposed equations are etcMm = kc times et0Mm, cropUseM3 = etcMm times areaM2 divided by 1000, and grossM3 = cropUseM3 divided by declared efficiencyFraction. When efficiency is unknown, grossM3 remains null. Rain is displayed without subtraction. This method lacks soil water balance and cannot prescribe when to irrigate.

Teaching example: 6 mm ET0, Kc 1.15 and 5000 m2 produce 6.9 mm ETc, 34.5 m3 crop use and 38.333... m3 gross at efficiency 0.90. Seven identical days total 268.333... m3 gross before display rounding. Historical monthly low/typical/high scenarios use past years and are not forecasts.

MS5 and MS6 separately convert declared duration and flow to water volume: durationMin times 60 times flowLps divided by 1000. For 120 minutes and 5 L/s the result is 36 m3. Duration alone produces UNKNOWN. MS5 uses recorded use instead of planned use for a day and must avoid double subtraction. Storage projections require declared storage and a fresh reading. Farms without storage receive delivery dates, delays and demand context, with no depletion date or sufficiency ratio.

MS6 uses proposed anomaly limits of 30 percent and 5 m3, with configurable thresholds still requiring acceptance. A flag is a discrepancy with UNKNOWN cause. It does not establish a leak or savings. Zero planned volume, incomplete recorded quantities and comparison with net crop use require the decisions in REFERENCE-DECISIONS.md.

## Shared Python screening proposal

The team proposes FastAPI with a pretrained leaf classifier, called only by MS6. No training is planned. POST /predict-leaf accepts an image and cropCode, with proposed JPEG/PNG and 5 MB constraints. It returns CLASSIFIED, UNCERTAIN, UNSUPPORTED_CROP or INVALID_IMAGE, with applicable score, model/version and limitations. The proposed threshold starts at 0.85 subject to testing. Confidence is a model score and does not establish a calibrated probability of a correct diagnosis.

Choose a model only after licence and class coverage review and an independent field-photo gate using at least 50 permitted examples, with a declared pass line before testing. No model, licence approval or performance measurement exists yet. Store optional result metadata in MS6 only after approval, with no image persistence. A shared PostgreSQL result table is a possible professor-requested change, not an implemented feature.

Current Python code is only a FastAPI process-health scaffold that truthfully reports modelLoaded false. The previous weather sample is retired on this migration branch and remains recoverable in Git. The proposed model-ready health contract and actual Java-to-Python inference are pending.

## Repository team planning and risks

The repository keeps Backend, Frontend, Documentation/Presentation, Documentation/Diagrams, API-Contracts, Technical-Document and Infrastructure. The migration preserves Maven projects through Git moves, keeps ports and hello text, and imports the actual Angular six-service status implementation. Historical module branches remain intact. The recovery tag checkpoint/pre-architecture-migration-2026-11-17 and migration history preserve the earlier checkout. No rollout to historical branches is performed.

Professor: Badia Bouhdid (GitHub badi3a), identified by the team as Badi3a. The screenshot lists the professor as a collaborator. The professor is not a student module owner.

| Module | Confirmed student owner | Status |
| --- | --- | --- |
| MS1 Farm & Plot Management | Yesmine Fattoum | Confirmed by the team |
| MS2 Agro-Environment | Ghada Khadhraoui | Confirmed by the team |
| MS3 Crop Suitability & Seasons | Emna Dridi | Confirmed by the team |
| MS4 Water Demand Estimates | Pending response | Leave unassigned for now |
| MS5 Seasonal Water Budget & Supply | Pending response | Leave unassigned for now |
| MS6 Irrigation Journal & Analytics | Pending response | Leave unassigned for now |

Shared platform tasks and Python lead/reviewer remain to be assigned. The user reports GitHub issues, project tracking and contribution evidence completed. This update records that confirmation without claiming a fresh remote audit. The supplied collaborator screenshot shows Badi3a accepted and Emna's invitation awaiting a response at capture time. Other collaborator handles do not establish module ownership.


Session 4 requires review and approval. The provisional future schedule follows the AWD deck: Session 5 Gateway, Session 6 synchronous communication, Session 7 messaging, Session 8 security, Session 9 Docker, Session 10 final defense. No new business development is performed during this migration.

The main risks are acceptance of the shared Python/database design, remaining module/shared-task ownership, and unresolved version/event/unknown-data contracts. Mitigations are written professor clarification, authentic student review/commits, and a contract freeze before coding. Provider and model uncertainty require sources, timestamps, nulls and explicit limitations. Version compatibility and laptop resource limits require later platform tests.

## Oral presentation and submission

The presentation was prepared outside this repository and is not changed by this update. Its final export must be included in Documentation/Presentation and the Blackboard package to meet the official deliverables. The defense guide is a rehearsal aid; reconcile its timing and content with that external deck. The planned ten-minute running order assigns two minutes to topic/workflow/architecture, six minutes to the six owners, then two minutes to communications, shared Python, Git/planning and the approval/demo wrap-up. Each module's diagram and API slide share its sixty-second allocation. The defense guide contains individual scripts and concept questions. Rehearsal and actual speaking readiness remain unverified. The official deliverables allow ten to fifteen minutes while the rubric agenda targets ten; the plan uses ten.

One student must submit the public repository link, project name, real team members, technical document, presentation and overall diagram to Blackboard. The teacher must be a repository collaborator. The union of the two official checklists is used. The user reports the GitHub setup completed and the screenshot confirms the professor as a collaborator. Blackboard submission and receipt are not confirmed. The runnable migration remains local; published main documentation does not establish that its new service folders are present on main. Demonstrate the tested checkout and agree its submission branch with the professor. The official grid is worth 12 team points plus 8 individual points. A local audit cannot award a grade or verify live oral performance.

## Verification and outstanding decisions

Actual commands, results and limitations are recorded in Documentation/VERIFICATION.md. The final submission checks below summarize outstanding official evidence. The official grid remains in Documentation/References/Validation1_Evaluation_Grid.pdf. Business acceptance scenarios in the handbooks remain not executed. Gateway, discovery, Config, Keycloak, databases, RabbitMQ, Docker and model inference are proposed. No evidence for them is inferred from a hello response.

Before rollout, settle the six-student/shared-service interpretation, database choice, workshop versions and initialization permission with the professor. The team must also resolve plan/profile keying, duplicate publication identity, overlapping plan ordering, record correction semantics and unknown comparison basis. The full proposed corrections are in REFERENCE-DECISIONS.md. Original sources remain unchanged.

## Final submission checks

| Official requirement or design decision | Current evidence | Remaining action |
| --- | --- | --- |
| Technical report in Word or LaTeX | This report, editable LaTeX and matching compiled PDF | Review the final content |
| Presentation uploaded to Documentation/Presentation | User says slides were completed externally; this task leaves them untouched | Export and upload the final external deck, unless already uploaded separately |
| Coherent overall architecture | Adopted architecture embedded here; supplied PNG retained | Explain or later align the supplied PNG differences with professor approval |
| Public repository, task tracking and contributions | Completed according to the user's confirmation; professor collaborator visible in screenshot | Open the actual evidence during defense |
| Initialized projects that compile and start | Prior local migration tests in VERIFICATION.md | Keep the tested migration checkout available; agree what code branch is submitted |
| Six-service and advanced shared-service interpretation | Six Java services and proposed stateless FastAPI | Ask professor to accept the six-student adaptation and advanced database choice |
| Data model and interaction coherence | Six class models and API/event drafts | Resolve D07-D14 key, revision, correction and unknown-value decisions before implementation |
| Oral presentation and questions | Defense guide and proposed ten-minute timing | Rehearse with every owner, up to one minute per module |
| Blackboard package | Official checklist available | One member submits link, project name, team, report, final slides and overall diagram; keep receipt |

No new business functionality is required to finish this design milestone. Business logic, model inference, persistence, security and messaging implementation belong to later approved sessions.
