# AquaWise Tunisia

AquaWise Tunisia is an academic microservices project for farmers managing irrigation in Tunisia. It brings together farm and plot information, environmental context, crop suitability checks, reference water-demand estimates, water deliveries and an irrigation journal.

The team has adopted the six-service design below. Business APIs, persistence and platform integration remain proposed and require professor approval before development. The initialized applications and their existing hello demo are retained in the local migration checkout.

## Design references

The [architecture proposal](Documentation/References/AquaWise_Architecture_Proposed_v1.md), [shared integration rules](Documentation/References/00_AquaWise_Shared_Integration_Rules.md), six service handbooks linked below and the [shared Python handbook](Documentation/References/07_SHARED_Python_Plant_Disease_Screening_Handbook.md) form the nine reference documents for this design. Proposed corrections and unresolved questions are recorded in [design decisions](Documentation/REFERENCE-DECISIONS.md).

## Farmer workflow

The MVP has one farmer owner per farm. The farmer registers a farm and plots, declares irrigation setup, reviews sourced weather and optional soil observations, and considers crop suitability checks before confirming a planting. The farmer then requests reference demand estimates, tracks water deliveries and records irrigation for comparison with the plan.

Storage readings and conditional projections apply to farmers with storage. Historical low/typical/high scenarios support seasonal planning. Optional leaf-image screening through MS6 requires scope and model approval.

## Six microservices

| Module and handbook | Responsibility and owned data | Proposed database |
| --- | --- | --- |
| [MS1 — Farm & Plot Management](Documentation/References/01_MS1_Farm_and_Plot_Student_Handbook.md) | Farms, plots, owner identity, area, location and irrigation setup. Provides farm/plot ownership checks. | `farm_db` |
| [MS2 — Agro-Environment](Documentation/References/02_MS2_Agro_Environment_Student_Handbook.md) | Weather snapshots, historical climate summaries, private soil observations and optional soil-map estimates, with provenance. | `environment_db` |
| [MS3 — Crop Suitability & Seasons](Documentation/References/03_MS3_Crop_Suitability_and_Seasons_Student_Handbook.md) | Sourced crop profiles, three explainable suitability checks, selected plantings and daily crop coefficients (Kc). | `crop_db` |
| [MS4 — Water Demand Estimates](Documentation/References/04_MS4_Water_Demand_Estimates_Student_Handbook.md) | Daily, weekly and seasonal reference demand, saved inputs, method versions and plan revisions. Owns crop-water-demand calculations. | `water_estimate_db` |
| [MS5 — Seasonal Water Budget & Supply](Documentation/References/05_MS5_Seasonal_Water_Budget_and_Supply_Student_Handbook.md) | Sources, deliveries, storage readings, scenario budgets and local copies of planned/recorded use. Gets crop demand from MS4. | `supply_db` |
| [MS6 — Irrigation Journal & Analytics](Documentation/References/06_MS6_Irrigation_Journal_and_Analytics_Student_Handbook.md) | Irrigation records, plan copies, daily comparisons and optional screening metadata. Shows discrepancies with context. | `journal_db` |

Each service owns an isolated database and credentials. Six MySQL databases on one instance are proposed, pending professor confirmation. Services exchange data through APIs and events. Cross-service UUIDs identify records owned elsewhere.

## Shared Python component

The team proposes FastAPI with an existing pretrained plant-leaf model. MS6 checks plot ownership before sending an image and crop code over internal HTTP. Screening returns a possible class or uncertainty, with model information and limitations. Images are transient in the proposed MVP.

Model selection, licensing, crop coverage, independent field-photo evaluation and the shared-service database requirement remain open. The current Python scaffold provides initialization health with `modelLoaded: false`. Screening and the MS6 inference call remain proposed.

## Technical architecture

| Component | Proposed role |
| --- | --- |
| Angular and Spring Boot | Shared web client and six student-owned business services |
| Spring Cloud Gateway | Public business API entry point with explicit routes |
| Keycloak | Login and JWT issuance; services validate tokens and use MS1 for ownership checks |
| Eureka and Spring Cloud Config | Service discovery and centralized configuration |
| OpenFeign | Synchronous Java calls with timeouts and defined failures |
| RabbitMQ | Saved-plan and irrigation-record events |
| MySQL and JPA | Isolated persistence for each Java service |
| Python and FastAPI | Shared pretrained screening proposal |
| Docker Compose | Proposed deployment environment |

Open-Meteo is the proposed weather and historical-climate provider. Manual soil entry is the baseline; automatic soil-map access is an optional feasibility task. Provider values retain source and fetch-time information.

The [supplied global architecture illustration](https://github.com/ghadakhadhraoui/AquaWise_Tunisia_DAS_I1/blob/main/Documentation/Diagrams/01-global-architecture.png) is published for review. Its service labels, database choices and several connections need alignment with the adopted design above, as noted in the [diagram index](Documentation/Diagrams/README.md).

### Communications

REST supplies information needed before an operation can finish. MS2 calls MS1. MS3 calls MS1 and MS2. MS4 calls MS1, MS2 and MS3. MS5 calls MS1 and MS4. MS6 calls MS1, optional MS2 for past weather context, and shared Python. MS1 has no outgoing business-service calls.

Private operations require validated identity and ownership. Java callers forward the validated user JWT. MS6 sends only the image and crop code to Python after checking access. Internal endpoints stay outside public Gateway routes. Required ownership checks fail closed during dependency outages.

RabbitMQ uses the proposed topic exchange `aquawise.events`:

| Routing key | Publisher | Consumers |
| --- | --- | --- |
| `water.plan.created` | MS4 | MS5 and MS6 |
| `water.plan.revised` | MS4 | MS5 and MS6 |
| `irrigation.recorded` | MS6 | MS5 |

Plan messages carry daily values and a revision. Consumers use unique event IDs and revision checks, then acknowledge after the local transaction commits. Database persistence and publication are separate steps. Payloads and unresolved details are in the [event contracts](Documentation/API-Contracts/events.md).

## Data conventions and limits

IDs use UUID text. `ownerSub` comes from the validated JWT subject. Calendar dates use `Africa/Tunis`; timestamps use UTC. Field names identify units, including `areaM2`, `et0Mm`, `grossM3`, `flowLps` and `durationMin`. Unknown values use `null` with `UNKNOWN`. Zero is reserved for a known zero value. Calculations retain precision until display rounding.

Values carry `DECLARED`, `FORECAST`, `ESTIMATED`, `SCENARIO` or `UNKNOWN` provenance. Demo fixtures carry `demoData: true`. Historical scenarios describe past-year variability. Crop checks explain their sources and uncertainties. Demand estimates omit soil water balance, so pumping decisions remain with the farmer. Storage projections depend on declared storage and adequate inputs. Journal differences retain an unknown cause. Leaf screening carries uncertainty and model limitations.

## Repository and current status

```text
Backend/                         Backend workspace
Frontend/                        Client workspace
Documentation/Diagrams/          UML, architecture and communication diagrams
Documentation/API-Contracts/     Proposed endpoints and events
Documentation/References/        Nine design references and professor requirements
Documentation/Presentation/      Presentation workspace
Documentation/Technical-Document/ Technical report workspace
Infrastructure/                  Platform workspace
```

The default branch currently publishes design documentation and diagrams. The local branch `migration/validation1-new-architecture-2026-11-17` contains the initialized Java, Angular and FastAPI demo. Historical module branches retain earlier folder names and business meanings; their rollout requires a team decision.

Previous local checks passed for six Maven builds and existing tests, independent hello/health requests, the Angular build and real ONLINE/OFFLINE checks. Python process health was also checked. The [verification record](Documentation/VERIFICATION.md) identifies the checkout tested and unverified components.

### Run the existing local demo

These commands require the existing local migration checkout. Use JDK 21, Maven 3.9 or later, and Node.js 24 with npm. Spring Boot 4.0.9 is retained from the existing projects; future Spring Cloud and Swagger versions need workshop alignment.

```powershell
git switch migration/validation1-new-architecture-2026-11-17
mvn -f Backend/farm-plot-service/pom.xml clean verify
mvn -f Backend/farm-plot-service/pom.xml spring-boot:run
```

| Module | Local project under `Backend/` | Hello URL |
| --- | --- | --- |
| MS1 | `farm-plot-service` | http://localhost:8081/hello |
| MS2 | `agro-environment-service` | http://localhost:8082/hello |
| MS3 | `crop-suitability-service` | http://localhost:8083/hello |
| MS4 | `water-demand-service` | http://localhost:8084/hello |
| MS5 | `water-budget-service` | http://localhost:8085/hello |
| MS6 | `irrigation-journal-service` | http://localhost:8086/hello |

Run commands from the repository root. Substitute the project directory for each service and keep its terminal open. Stop an instance with `Ctrl+C` before restarting on the same port. The endpoints return `Hello from MS1` through `Hello from MS6`; their health path is `/actuator/health`.

Run Angular in a separate terminal:

```powershell
cd Frontend
npm ci
npm start
```

Open http://localhost:4200. The existing development proxy checks the six hello endpoints. Python initialization instructions are in `Backend/shared-leaf-screening/README.md` in the local migration checkout. Business interfaces and protected Gateway routing remain proposed.

## Validation documents and remaining decisions

- [Diagrams and editable sources](Documentation/Diagrams/README.md)
- [Global UML use cases](Documentation/Diagrams/15-global-use-cases.svg)
- [Service API contracts, events and shared Python contract](Documentation/API-Contracts/README.md)
- [Unresolved design decisions](Documentation/REFERENCE-DECISIONS.md)
- [Official required deliverables](Documentation/References/AWD_Required_Deliverables.pdf) and [evaluation grid](Documentation/References/Validation1_Evaluation_Grid.pdf)

The [technical report PDF](Documentation/Technical-Document/Validation-1.pdf), [editable LaTeX source](Documentation/Technical-Document/Validation-1.tex), [defense guide](Documentation/SESSION4_DEFENSE_GUIDE.md) and [team plan](Documentation/TEAM-PLAN.md) are published here. The final presentation is prepared externally and is unchanged by this update. Export it into Documentation/Presentation for submission. See the [submission checklist](Documentation/SUBMISSION.md).

Confirmed module owners are Yesmine Fattoum (MS1), Ghada Khadhraoui (MS2), Noor Al Yaqeen Babay (MS3), Omar Hlal (MS4), Emna Dridi (MS5), Firas Hassine (MS6). Badi3a (GitHub badi3a) is the professor. Shared-task owners, student handles and the Python lead/reviewer await confirmation. The user confirms GitHub issues, project tracking and contribution evidence completed; the supplied screenshot shows the professor as a collaborator. Each student must provide authentic contribution evidence and present their own module in at most one minute. The prepared running order targets ten minutes, followed by the professor's question round.

Before submission, confirm the six-student/shared Python and advanced-database interpretation, isolated MySQL deployment, workshop versions and operation-level UML expectations with the professor. The team must settle the documented identifier, revision, correction and unknown-data rules, keep the completed GitHub evidence available, rehearse, and assign one Blackboard submitter. Further executable changes and publication require approval.
