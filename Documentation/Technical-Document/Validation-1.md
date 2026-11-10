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

| Owner | Data and decisions | Planned store |
| --- | --- | --- |
| Common · User & Farm Team | UserProfile, Membership and WorkerAssignment. Owns farm permissions and worker-to-task links | MySQL `mysql_users` |
| MS1 · Farm & Field | Farm, Field, WaterSource and Equipment. Owns geometry, areas and resource facts | MySQL `mysql_farms` |
| MS2 · Crop & Soil | Crop, Season, GrowthStage and SoilProfile. Owns agronomic parameters and their dates | MySQL `mysql_cropsoil` |
| MS3 · Weather & Climate | WeatherLocation, Forecast and Observation. Owns normalization, provenance and freshness | MySQL `mysql_weather` |
| MS4 · Irrigation | Estimate, Schedule, IrrigationTask and ConstraintCheck. Owns planning, operational state and completion | MySQL `mysql_irrigation` |
| MS5 · Water Analytics | ConsumptionRecord, UsageSummary and TariffSnapshot. Owns usage history and reports | MongoDB `mongo_analytics` |

MySQL fits relationships and state transitions that need local transactional consistency. MS5 uses MongoDB to store immutable consumption event records with optional tariff metadata and aggregate by farm, field and time. Plan unique indexes for event and task IDs, plus a farm/time query index. Foreign service IDs are references only. Assignments belong to Common while task execution belongs to MS4. Resource inventory belongs to MS1 while scheduling decisions belong to MS4. Keycloak owns identities and credentials. [Class diagrams](../Diagrams/README.md) detail the proposed models.

## 5. Technical architecture

![Target architecture](../Diagrams/01-architecture.svg)

Angular obtains an OIDC token from Keycloak and uses Spring Cloud Gateway for public REST requests. Eureka provides discovery and Spring Cloud Config centralizes configuration. Docker Compose is the planned local integration runtime. Service-specific credentials isolate the five MySQL databases and MS5 MongoDB database. Keycloak has its own infrastructure storage. RabbitMQ carries durable domain events.

Spring Boot **4.0.9** and Spring Cloud **2025.1.4** are the design baseline. The [Spring Cloud 2025.1.4 release](https://spring.io/blog/2026/10/23/spring-cloud-2025-1-4-has-been-released/) is based on Boot 4.0.9. JDK 21 is the build target. The service POMs use Boot's dependency management now. Adopt the Cloud release-train BOM when a Cloud component is introduced. Angular 21 supports the available Node 24 runtime according to the [Angular version matrix](https://angular.dev/reference/versions).

Validation 1 initializes the six Boot applications and Angular home page. Gateway, Eureka, Config, Keycloak, database integrations, OpenFeign, RabbitMQ, Compose and Swagger remain part of the proposed runtime.

## 6. API contracts

| Service | Representative draft operation |
| --- | --- |
| Common | `GET /api/v1/users/me` |
| MS1 | `POST /api/v1/farms/{farmId}/fields` |
| MS2 | `PUT /api/v1/fields/{fieldId}/soil` |
| MS3 | `GET /api/v1/farms/{farmId}/weather/forecast` |
| MS4 | `POST /api/v1/fields/{fieldId}/irrigation-estimates` |
| MS5 | `GET /api/v1/farms/{farmId}/water-analytics` |

The [API contracts](../API-Contracts/README.md) define request and response fields, HTTP status codes, role requirements and dependency behavior. Publish OpenAPI descriptions and Swagger UI during implementation. Today each application exposes `GET /actuator/health`.

## 7. Synchronous communication

MS4 resolves field and farm scope in MS1, checks the subject's permissions with Common, and requests dated crop and weather inputs from MS2 and MS3. OpenFeign fits these reads because the request needs current inputs before it can proceed. Use bounded timeouts and retries for safe reads only. Missing required data yields 422, and unavailable or stale upstream data yields 503. Scheduling refreshes current resource constraints. The [interaction inventory](../API-Contracts/README.md) covers all proposed REST calls and their failure handling.

## 8. Asynchronous communication

MS4 saves task completion and a `WaterConsumptionRecorded.v1` outbox entry in a single MySQL transaction. A relay retries publication until RabbitMQ confirms it. MS5 persists the consumption record before acknowledging delivery and uses unique keys to prevent duplicate accounting. Reporting is eventually consistent and displays its refresh time. `FarmRegistered.v1` bootstraps the initial owner membership without introducing a synchronous dependency cycle. The [event contracts](../API-Contracts/events.md) define routing keys, payloads and replay behavior.

## 9. Security and Keycloak

Use Authorization Code with PKCE for Angular. Gateway and downstream APIs validate signature, issuer, audience and token expiration. Keep per-farm memberships and worker assignments in Common so authorization reflects the current farm scope. Protect internal routes with audience-scoped service credentials. Deny access if membership cannot be verified. Use TLS in shared deployments, scoped database accounts, environment-managed secrets and redacted application logs. Limit management endpoints in deployed environments.

## 10. GitHub and team responsibilities

Use the existing GitHub repository and one focused branch per change. Link issues to reviewable pull requests, and include test evidence. Record work under each contributor's own Git identity. [Team plan](../TEAM-PLAN.md) lists proposed roles, issue descriptions and board stages.

| Presenter slot | Responsibility | Demonstration |
| --- | --- | --- |
| 1 | Common, shared team service | Farm membership and task assignment |
| 2 | MS1 | Field and resource context |
| 3 | MS2 | Dated crop and soil context |
| 4 | MS3 | Forecast provenance and freshness |
| 5 | MS4 | Estimate and completion boundaries |
| 6 | MS5 | Duplicate-safe analytics and MongoDB |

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

The proposal separates access, farm inventory, agronomy, weather, irrigation operations and analytics by data ownership. Validation 1 seeks approval for those boundaries and the main integration contracts. Forecast provider, agronomic method, freshness thresholds and tariff sourcing remain decisions for later iterations.

This report follows the supplied Session 4 brief. The professor's deliverables and evaluation-grid PDFs were unavailable in the inspected Documents and attachment locations.
