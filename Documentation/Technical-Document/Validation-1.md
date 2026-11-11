# AquaWise Tunisia

**Technical design for Validation 1 · Session 4**<br>
ESPRIT · Academic Spring Boot microservices project<br>
Team of six students · Presenter assignments pending confirmation

**Review scope** · Proposed architecture, interfaces and independently runnable service skeletons.

<div class="page-break"></div>

## 1. Project introduction and environmental context

AquaWise Tunisia helps farm teams plan irrigation, record measured water use and compare the result with the plan. Tunisia faces water scarcity and climate pressures that complicate agricultural water management. The [World Bank Tunisia Country Climate and Development Report](https://www.worldbank.org/en/country/tunisia/publication/tunisia-country-climate-and-development-report) provides the environmental context. The prototype has no measured conservation outcome.

## 2. Proposed solution and users

| Actor | Main responsibilities |
| --- | --- |
| Farmer / owner | Registers farms, grants access and reviews usage |
| Farm manager | Maintains field records, approves schedules and assigns work |
| Agricultural advisor | Reviews authorized farms and maintains agronomic inputs where permitted |
| Farm worker | Completes assigned tasks and enters measured water volume |

The application links a farm's physical inventory, current crop and soil inputs, and fresh weather data to an estimate. The manager reviews constraints and approves a schedule. The team compares measured volume with the stored plan after completion.

### Illustrative farmer scenario

A manager on a vegetable farm in Nabeul requests an estimate for a field with an active planting season. The system retrieves field area, irrigation capacity, crop and soil parameters, and forecast data. When required data is stale, it asks the manager to refresh it. When inputs support a feasible plan, the manager approves a schedule and assigns a worker. The worker records the actual volume on completion. The manager later compares planned and recorded volume. This example represents a realistic workflow for design discussion and is a hypothetical scenario.

## 3. Requirements

| ID | Requirement | Post-approval acceptance evidence |
| --- | --- | --- |
| F1 | Manage profiles, memberships and assignments | A worker can update an assigned task and receives 403 for an unassigned task |
| F2 | Maintain farms, fields, water sources and equipment | A field lookup returns location, area and relevant resource constraints |
| F3 | Maintain crop seasons, stages and soil data | A dated lookup resolves the appropriate season and soil profile |
| F4 | Provide timestamped weather with provenance | A stale forecast is rejected for a new estimate |
| F5 | Estimate, schedule and track irrigation | Scheduling rechecks limits and task completion records measured volume |
| F6 | Compare processed actual and planned consumption | Replaying an event does not increase usage totals |
| N1 | Isolate data and enforce scoped access | Cross-farm requests fail and each service uses separate database credentials |
| N2 | Preserve completion across outages | A broker outage leaves a durable outbox record for retry |
| N3 | Trace and explain recommendations | Estimate stores input timestamps, units and constraint results |
| N4 | Keep local development reproducible | Each skeleton starts on JDK 21 with no dependency on external services |

## 4. Service decomposition and data ownership

| Official module | Owned model and decisions | Store |
| --- | --- | --- |
| MS1 – User & Access Management (NEW) | UserProfile, FarmMembership, FarmInvitation, WorkerAssignment | MySQL mysql_users |
| MS2 – Farm & Field Management | Farm, Field, WaterSource, Pump, IrrigationSystem | MySQL mysql_farms |
| MS3 – Crop & Soil Management | Crop, CropVariety, PlantingSeason, GrowthStage, SoilProfile, SoilMeasurement | MySQL mysql_cropsoil |
| MS4 – Weather & Climate Intelligence | WeatherProvider, WeatherLocation, WeatherObservation, WeatherForecast, ClimateAlert | MySQL mysql_weather |
| MS5 – Smart Irrigation Planning | WaterRequirement, IrrigationPlan, IrrigationSchedule, IrrigationTask, IrrigationConstraint | MySQL mysql_irrigation |
| MS6 – Water Consumption & Analytics | WaterConsumptionRecord, WaterBudget, ConsumptionSummary, EfficiencyReport, WaterCostRecord | MongoDB mongo_analytics |

The [data dictionary](../DATA-MODEL.md) defines all 30 classes, private Java-typed attributes, proposed operations, enum values, multiplicities and validation rules. [Six class diagrams](../Diagrams/README.md) are the visual reference. They describe planned business behavior.

MS1 owns permissions, invitations and worker assignments; Keycloak owns authentication credentials. MS2 owns physical resources and equipment. MS3 owns crop/soil definitions and dated seasons. MS4 owns normalized weather provenance and freshness. MS5 owns requirements, plan approval, schedules and operational task completion. MS6 owns reporting projections, advisory budgets, price snapshots and computed reports.

MySQL supports local relational consistency for MS1–MS5. MS6 stores WaterConsumptionRecord, WaterBudget and WaterCostRecord in MongoDB. ConsumptionSummary and EfficiencyReport are computed query DTOs. Unique eventId and taskId indexes prevent duplicate consumption records. Cross-service references are UUID attributes, with no cross-service JPA associations or database foreign keys.

### Planning trace and measurements

A WaterRequirement preserves the selected plantingSeasonId, forecast ID, area, Kc, ET, effective rain and soil snapshot, plus calculation method version and expiry. A reviewed IrrigationPlan references one requirement. It can split approved volume into multiple IrrigationSchedule slots. Each accepted schedule creates one IrrigationTask. A plan owns its IrrigationConstraint check results.

The crop water method, effective rainfall method and soil interpretation remain proposed. No agronomic algorithm or automatic pump actuation is implemented. Scheduling must refresh resource context and serialize conflicting reservations. Actual execution measurements are stored in MS5 and copied to MS6 as immutable event projections.

### Reporting and cost semantics

ConsumptionSummary sums processed measuredVolumeM3 and plannedVolumeM3. EfficiencyReport currently quantifies planning variance. varianceM3 is consumed minus planned, and variancePercent is that difference divided by planned, multiplied by 100. A zero planned denominator yields null. Physical agronomic efficiency requires additional evidence and an approved definition.

WaterBudget is an advisory volume allocation for a farm or field and period. It supports comparison in MS6. MS5 hard resource checks use MS2 availability and capacity. WaterCostRecord preserves tariffPerM3, tariffSource and effective date. Unpriced records remain visible as unpricedVolumeM3. Price totals use an agreed rounding mode with three TND fractional digits.


## 5. Technical architecture

![Target architecture](../Diagrams/01-architecture.svg)

Angular obtains an OIDC token from Keycloak and uses Spring Cloud Gateway for public REST requests. Eureka provides discovery and Spring Cloud Config centralizes configuration. Docker Compose is the planned local integration runtime. Service-specific credentials isolate the five MySQL databases and MS6 MongoDB database. Keycloak has its own infrastructure storage. RabbitMQ carries durable domain events.

Spring Boot **4.0.9** and Spring Cloud **2025.1.4** are the design baseline. The [Spring Cloud 2025.1.4 release](https://spring.io/blog/2026/10/23/spring-cloud-2025-1-4-has-been-released/) is based on Boot 4.0.9. JDK 21 is the build target. The service POMs use Boot's dependency management now. Adopt the Cloud release-train BOM when a Cloud component is introduced. Angular 21 supports the available Node 24 runtime according to the [Angular version matrix](https://angular.dev/reference/versions).

Validation 1 initializes the six Boot applications and Angular home page. Gateway, Eureka, Config, Keycloak, database integrations, OpenFeign, RabbitMQ, Compose and Swagger remain part of the proposed runtime.

## 6. API contracts

| Service | Representative draft operation |
| --- | --- |
| MS1 – User & Access Management (NEW) | `GET /api/v1/users/me` |
| MS2 | `POST /api/v1/farms/{farmId}/fields` |
| MS3 | `PUT /api/v1/fields/{fieldId}/soil` |
| MS4 | `GET /api/v1/farms/{farmId}/weather/forecast` |
| MS5 | `POST /api/v1/fields/{fieldId}/irrigation-estimates` |
| MS6 | `GET /api/v1/farms/{farmId}/water-analytics` |

The [API contracts](../API-Contracts/README.md) align entity and event fields such as plantingSeasonId, plannedVolumeM3, measuredVolumeM3 and executionStatus. They define request and response fields, HTTP status codes, role requirements and dependency behavior. Publish OpenAPI descriptions and Swagger UI during implementation. Today each application exposes `GET /actuator/health`.

## 7. Synchronous communication

MS5 resolves field and farm scope in MS2, checks the subject's permissions with User & Access, and requests dated crop and weather inputs from MS3 and MS4. OpenFeign fits these reads because the request needs current inputs before it can proceed. Use bounded timeouts and retries for safe reads only. Missing required data yields 422, and unavailable or stale upstream data yields 503. Scheduling refreshes current resource constraints. The [interaction inventory](../API-Contracts/README.md) covers all proposed REST calls and their failure handling.

## 8. Asynchronous communication

MS5 accepts measuredVolumeM3 and measurementMethod at completion, then saves task completion and a `WaterConsumptionRecorded.v1` outbox entry in a single MySQL transaction. A relay retries publication until RabbitMQ confirms it. MS6 persists the consumption record before acknowledging delivery and uses unique keys to prevent duplicate accounting. Reporting is eventually consistent and displays its refresh time. `FarmRegistered.v1` bootstraps the initial owner membership without introducing a synchronous dependency cycle. The [event contracts](../API-Contracts/events.md) define routing keys, payloads and replay behavior.

## 9. Security and Keycloak

Use Authorization Code with PKCE for Angular. Gateway and downstream APIs validate signature, issuer, audience and token expiration. Keep per-farm memberships and worker assignments in User & Access so authorization reflects the current farm scope. Protect internal routes with audience-scoped service credentials. Deny access if membership cannot be verified. Use TLS in shared deployments, scoped database accounts, environment-managed secrets and redacted application logs. Limit management endpoints in deployed environments.

## 10. GitHub and team responsibilities

Use the existing GitHub repository and one focused branch per change. Link issues to reviewable pull requests, and include test evidence. Record work under each contributor's own Git identity. [Team plan](../TEAM-PLAN.md) lists proposed roles, issue descriptions and board stages.

| Presenter slot | Responsibility | Demonstration |
| --- | --- | --- |
| 1 | MS1 – User & Access Management (NEW) | Farm membership and task assignment |
| 2 | MS2 | Field and resource context |
| 3 | MS3 | Dated crop and soil context |
| 4 | MS4 | Forecast provenance and freshness |
| 5 | MS5 | Estimate and completion boundaries |
| 6 | MS6 | Duplicate-safe analytics and MongoDB |

## 11. Development timeline

| Milestone | Evidence |
| --- | --- |
| Session 4 | Review scope, models and interfaces. Demonstrate service health |
| First iteration after approval | Keycloak realm, gateway, discovery, config and private stores |
| Second iteration | Core CRUD, scoped access and forecast adapter |
| Third iteration | Scheduling, task completion, event delivery and analytics |
| Integration and defense | Failure tests, security checks, dry run and authentic contribution evidence |

## 12. Risks and mitigation

| Risk | Mitigation |
| --- | --- |
| Sparse or stale weather and soil inputs | Track freshness and block estimates missing required data |
| Model assumptions unsuitable for local practice | Validate parameters and constraints with an agricultural advisor before relying on recommendations |
| Cross-farm disclosure | Enforce membership in services and test wrong-farm and unassigned-worker requests |
| Duplicate events or broker outage | Transactional outbox, idempotent storage, retries and dead-letter review |
| Volume or cost misinterpretation | Store units explicitly and surface unpriced volume |
| Integration delay | Agree on contracts first and test each service independently |

## 13. Conclusion

The proposal separates access, farm inventory, agronomy, weather, irrigation operations and analytics by data ownership. The six module names are final for the team. Validation 1 seeks professor approval of detailed entities, constraints, interfaces and calculation assumptions. Forecast provider, agronomic method, freshness thresholds and tariff sourcing remain decisions for later iterations.

This report follows the supplied Session 4 brief. The professor's deliverables and evaluation-grid PDFs were unavailable in the inspected Documents and attachment locations.

The initial planning model uses one normalized daily WeatherForecast for the selected local day. sourceForecastId identifies that full interval. Missing full-day coverage blocks a requirement. Supporting several source intervals would require a later collection of forecast references. This is a proposed simplification.
