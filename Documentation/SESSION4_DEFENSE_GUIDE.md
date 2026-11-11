# AquaWise Tunisia — Session 4 defense guide

Read this guide first. Then open the six SVG class diagrams, the presentation and the technical report. The official six module names are final. Names in this guide match the class diagrams.

## 1. What our application does

AquaWise Tunisia helps a farm team plan irrigation and record water use. A farmer in Nabeul has a vegetable field. The manager enters the crop and soil data. The app is planned to read fresh weather, suggest a water requirement, and check the available water and equipment. The manager approves a plan. A worker completes the assigned task and enters the measured water volume. The manager can then compare the plan with the recorded amount.

This is a realistic example for explaining the design. We have no measured water-saving result. The calculation and business workflow are planned.

## 2. Why we chose microservices

We divided the application into six areas with clear owners. Each student can explain one area. Each service has its own project and database. It talks to another service through an API or an event. This helps us separate work, but it adds communication failures, security checks and deployment work.

## 3. The six official modules

| Official module | Job | Local project | Port |
| --- | --- | --- | --- |
| MS1 – User & Access Management (NEW) | Manage profiles, farm access and assignments. | user-access-service | 8081 |
| MS2 – Farm & Field Management | Manage farms, plots, sources and equipment. | farm-field-service | 8082 |
| MS3 – Crop & Soil Management | Manage crop cycles, growth stages and soil. | crop-soil-service | 8083 |
| MS4 – Weather & Climate Intelligence | Keep weather predictions, observations and alerts. | weather-climate-service | 8084 |
| MS5 – Smart Irrigation Planning | Turn reviewed input into plans, schedules and tasks. | smart-irrigation-service | 8085 |
| MS6 – Water Consumption & Analytics | Build water-use reports from processed completion events. | water-consumption-analytics-service | 8086 |

## 4. Read a class diagram

A class is one type of business object. For example, Field describes a plot. A minus sign means a private attribute. A plus sign means a public method. A method describes planned behavior. It does not prove that code exists.

- 1 means exactly one.
- 0..1 means zero or one. It is optional.
- 0..* means zero, one or many.
- 1..* means one or more.
- A solid arrow connects local classes. Read the number at each end.
- A filled diamond means strong ownership. We use it for a plan and its check results.
- A dashed arrow means a query or calculation uses another class. It does not create a stored foreign key.

We keep audit data when records are archived. We avoid extra inheritance and empty diamonds because the current model does not need them.

## 5. MS1 – User & Access Management (NEW)

Open [its class diagram](Diagrams/02-user-access-service.svg).

### UserProfile

Application profile linked to one Keycloak identity.

userId is our ID. keycloakUserId links to Keycloak. accountStatus controls app access. preferredLanguage and timeZone control display preferences.
### FarmMembership

One user's current farm role and access state.

farmId is the farm ID from MS2. role says what this user can do on that farm. joinedAt records when the user joined.
### FarmInvitation

A time-limited invitation to join a farm.

invitedEmail says who can accept. expiresAt limits the invitation. tokenHash protects the single-use invitation token.
### WorkerAssignment

Assigns an existing farm worker to an MS5 task.

membershipId identifies a worker on a farm. taskId points to the MS5 task. revokedAt ends the assignment.

### Every relationship in this diagram

- UserProfile → FarmMembership. A profile can have zero or many memberships. Each membership belongs to one profile.
- UserProfile → FarmInvitation. A profile can create many invitations. Each invitation has exactly one inviter. acceptedByUserId is an optional local reference after acceptance.
- FarmMembership → WorkerAssignment. A membership can receive many assignments. Every assignment belongs to one membership.

- UserProfile 0..1 → FarmInvitation 0..*. A profile can accept many invitations over time. Each invitation has zero or one accepting profile, recorded by acceptedByUserId.

### Allowed statuses and categories

- Language can be AR, FR, EN.
- AccountStatus can be ACTIVE, SUSPENDED, ARCHIVED.
- AccessRole can be OWNER, MANAGER, ADVISOR, WORKER.
- MembershipStatus can be ACTIVE, REVOKED.
- InvitationStatus can be PENDING, ACCEPTED, EXPIRED, REVOKED.

## 6. MS2 – Farm & Field Management

Open [its class diagram](Diagrams/03-farm-field-service.svg).

### Farm

Physical farm registry. Access ownership is managed by MS1.

totalAreaHa is farm area in hectares. governorate and delegation locate it. Cultivated area is the sum of active field areas.
### Field

A plot in exactly one farm.

fieldAreaHa is plot area in hectares. latitude and longitude locate the plot. farmId identifies its parent farm.
### WaterSource

Farm water source and timestamped available volume.

capacityM3 is storage capacity. availableVolumeM3 is the latest available water reading. availabilityMeasuredAt tells us how old it is.
### Pump

Pump attached to one farm water source.

flowRateM3H is the delivery rate per hour. pumpPowerKw is power in kW. operationalStatus says whether the pump can be used.
### IrrigationSystem

Field equipment and its delivery efficiency assumption.

irrigationMethod may be DRIP or SPRINKLER. irrigationEfficiencyPercent is an approved planning assumption. pumpId can be empty for gravity feed.

### Every relationship in this diagram

- Farm → Field. A farm can have many fields. A field belongs to exactly one farm. Historical fields are archived.
- Farm → WaterSource. A farm can own many water sources. Each source belongs to one farm.
- WaterSource → Pump. A source can feed many pumps. Each pump draws from one source in this initial design.
- Field → IrrigationSystem. A field can have many systems. Each system serves one field.
- WaterSource → IrrigationSystem. A source can supply many systems. Each system has one source.
- Pump → IrrigationSystem. A system may use one pump or gravity feed. One pump may support many systems, subject to concurrent capacity checks.

### Allowed statuses and categories

- OperationalStatus can be ACTIVE, MAINTENANCE, INACTIVE, ARCHIVED.
- WaterSourceType can be WELL, RESERVOIR, NETWORK, RAINWATER.
- IrrigationMethod can be DRIP, SPRINKLER, SURFACE.

## 7. MS3 – Crop & Soil Management

Open [its class diagram](Diagrams/04-crop-soil-service.svg).

### Crop

Crop species catalogue.

commonName is the everyday crop name. scientificName gives the species when known.
### CropVariety

Optional cultivar detail for a crop.

varietyName identifies a cultivar. expectedCycleDays estimates the growth cycle.
### PlantingSeason

A dated crop cycle for an external MS2 field.

fieldId points to MS2. plantingDate starts the crop cycle. expectedHarvestDate is an estimate. growthStageId selects the current stage.
### GrowthStage

Crop-specific stage parameters awaiting agronomic approval.

cropCoefficientKc is an input for an approved calculation. rootDepthCm is crop root depth. sequenceNumber orders stages.
### SoilProfile

One active soil characterization for an external field.

fieldCapacityPercent describes water retained after drainage. permanentWiltingPointPercent is the lower soil water limit. soilDepthCm states the sampled depth.
### SoilMeasurement

A dated moisture measurement in a soil profile.

moisturePercent is a measured soil water percentage. measuredAt records the time. measurementDepthCm says where it was measured.

### Every relationship in this diagram

- Crop → CropVariety. A crop can have many varieties. Each variety belongs to one crop.
- Crop → GrowthStage. A crop can have many stage definitions. Each definition belongs to one crop. Missing definitions block planning.
- Crop → PlantingSeason. A crop can appear in many seasons. Every season identifies one crop.
- CropVariety → PlantingSeason. A season may identify a variety. Each variety can be used in many seasons.
- GrowthStage → PlantingSeason. A season may have a current stage. The same stage definition can be used in many seasons.
- SoilProfile → PlantingSeason. A season can reference one profile. A profile can support many seasons over time.
- SoilProfile → SoilMeasurement. A soil profile can have many measurements. Each reading belongs to one profile.

### Allowed statuses and categories

- SeasonStatus can be PLANNED, ACTIVE, HARVESTED, CANCELLED.
- SoilTexture can be SANDY, LOAMY, CLAYEY, SILTY, OTHER.
- MeasurementMethod can be MANUAL, SENSOR, IMPORTED.

## 8. MS4 – Weather & Climate Intelligence

Open [its class diagram](Diagrams/05-weather-climate-service.svg).

### WeatherProvider

External weather source configuration and provenance.

name tells us the data source. freshnessMinutes is the maximum age allowed by the proposed rule.
### WeatherLocation

Normalized coordinates used for weather queries.

latitude and longitude locate the weather query. timeZone defines the local day.
### WeatherObservation

Actual observed weather for one location and provider.

observationTime is when weather was observed. receivedAt is when our app received it. dataQualityStatus helps reject poor data.
### WeatherForecast

Predicted weather for an explicit interval and issue time.

forecastIssuedAt is when the prediction was made. forecastTime and validUntil define its interval. referenceEvapotranspirationMm and precipitationMm are interval totals.
### ClimateAlert

Traceable weather warning for a location.

alertType names the risk, such as HEAT. severity shows urgency. validUntil ends the warning.

### Every relationship in this diagram

- WeatherProvider → WeatherObservation. A provider can supply many observations. Every observation names one provider.
- WeatherLocation → WeatherObservation. A location can have many observations. Each observation is for one location.
- WeatherProvider → WeatherForecast. A provider can issue many forecasts. Each forecast has one provider.
- WeatherLocation → WeatherForecast. A location can have many forecasts. Each forecast describes one location.
- WeatherProvider → ClimateAlert. A provider can issue many alerts. Each alert names one provider.
- WeatherLocation → ClimateAlert. A location can have many alerts. Each alert applies to one location in this initial design.

### Allowed statuses and categories

- DataQualityStatus can be ACCEPTED, INCOMPLETE, REJECTED.
- AlertType can be HEAT, FROST, HEAVY_RAIN, STRONG_WIND.
- Severity can be INFO, WARNING, CRITICAL.

## 9. MS5 – Smart Irrigation Planning

Open [its class diagram](Diagrams/06-smart-irrigation-service.svg).

### WaterRequirement

Auditable snapshot of the inputs and proposed water requirement.

plantingSeasonId and sourceForecastId explain the input sources. netWaterRequirementMm is depth. grossWaterRequirementM3 is the proposed delivered volume. expiresAt limits reuse.
### IrrigationPlan

Manager-reviewed proposal based on a requirement.

waterRequirementId links the estimate. planStatus records approval. approvedByUserId identifies the approving app user.
### IrrigationSchedule

A time slot on selected field equipment.

scheduledStart and scheduledEnd are the planned times. irrigationSystemId points to MS2 equipment. plannedVolumeM3 is the share allocated to this slot.
### IrrigationTask

Operational state and completion measurement for a scheduled task.

actualStart and actualEnd are real execution times. measuredVolumeM3 is the recorded amount. executionStatus records progress.
### IrrigationConstraint

The result of one limit check for a plan.

constraintType names the check. passed is true or false. checkedAt shows when it ran.

### Every relationship in this diagram

- WaterRequirement → IrrigationPlan. A requirement may become one plan. Each plan is based on exactly one requirement.
- IrrigationPlan → IrrigationSchedule. A draft plan may have no schedules. One plan can split the approved volume across several schedules. Each schedule belongs to one plan.
- IrrigationSchedule → IrrigationTask. Each accepted schedule creates exactly one task. A task belongs to exactly one schedule. A new attempt uses a new schedule.
- IrrigationPlan → IrrigationConstraint. A plan owns its check results. Checks have no independent lifecycle. Keep approved plans and their checks for audit.

### Allowed statuses and categories

- PlanStatus can be DRAFT, APPROVED, CANCELLED.
- Priority can be LOW, NORMAL, HIGH.
- ScheduleStatus can be SCHEDULED, CANCELLED, FINISHED.
- ExecutionStatus can be PENDING, RUNNING, COMPLETED, CANCELLED.
- ConstraintType can be SOURCE_VOLUME, FLOW_CAPACITY, WEATHER_FRESHNESS, INPUT_COMPLETENESS.
- MeasurementMethod can be MANUAL, SENSOR, IMPORTED.

## 10. MS6 – Water Consumption & Analytics

Open [its class diagram](Diagrams/07-water-consumption-analytics-service.svg).

### WaterConsumptionRecord

Immutable reporting projection of a completed MS5 task.

eventId prevents duplicate handling. taskId links the MS5 source. measuredVolumeM3 is copied from accepted completion evidence. recordedAt is local storage time.
### WaterBudget

An advisory volume allocation for reporting.

allocatedVolumeM3 is the reporting target for a period. An empty fieldId means a whole-farm target.
### ConsumptionSummary

Computed totals over processed consumption records.

consumedVolumeM3 sums measured records. plannedVolumeM3 sums their plans. recordCount shows how many completed tasks were processed.

This is calculated when a report is requested. It is not a permanent database entity.
### EfficiencyReport

Computed planning-variance and coverage report.

varianceM3 is actual minus planned. variancePercent compares that difference with the plan. dataCoveragePercent shows the share of priced records. This report shows planning variance.

This is calculated when a report is requested. It is not a permanent database entity.
### WaterCostRecord

Optional price snapshot for one usage record.

tariffPerM3 is price per cubic metre. totalCostTnd is volume times tariff. tariffSource records where the price came from.

### Every relationship in this diagram

- WaterConsumptionRecord → WaterCostRecord. A consumption record may have one cost snapshot. Each cost record prices exactly one consumption record.
- ConsumptionSummary → WaterConsumptionRecord. Each summary query may aggregate zero or many matching records. A record can be included in many different report queries. This is a query dependency, not a stored parent link.
- EfficiencyReport → ConsumptionSummary. Each variance report uses one computed summary for the same scope and period. A summary query can be reused by reports.
- ConsumptionSummary → WaterBudget. Each summary may be compared with one matching non-overlapping budget. A budget may be compared with many report queries. Matching uses scope and period.

### Allowed statuses and categories

- MeasurementMethod can be MANUAL, SENSOR, IMPORTED.

An immutable record stays unchanged after it is accepted. A projection is a local reporting copy of source data. A DTO is a result object returned by a query. Provenance means where data came from. Idempotent means repeating the same request has the same effect as doing it once.

## 11. IDs, keys and Java types

- UUID is a long unique identifier. It lets services create IDs independently.
- A primary key uniquely identifies a stored record inside its database.
- A foreign key can link records inside one MySQL database. For example, Field.farmId links to Farm in MS2.
- An ID from another microservice is a reference. For example, PlantingSeason.fieldId is checked through MS2. We do not create a JPA relationship across databases.
- An enum is a fixed list of values. For example, a task can be PENDING, RUNNING, COMPLETED or CANCELLED.
- BigDecimal is used for precise water quantities and money. UUID, String, Integer and Boolean have different jobs. LocalDate stores a date, while Instant stores a moment in UTC.

## 12. Our technology

| Technology | Simple explanation |
| --- | --- |
| Angular | Builds the page in the browser |
| Spring Boot | Starts each Java backend application |
| Maven | Downloads Java libraries, builds the app and runs tests |
| MySQL | Stores related business data for MS1–MS5 |
| MongoDB | Stores MS6 consumption projections, budgets and cost snapshots |
| API Gateway | Receives public API requests and routes them to a service |
| Eureka | Lets services discover each other |
| Config Server | Provides shared configuration to applications |
| Keycloak | Manages sign-in, passwords and identity tokens |
| OpenFeign | Lets one Spring service call another service's REST API |
| RabbitMQ | Delivers events between services |
| Docker | Runs an application in a container |
| Docker Compose | Starts a group of local containers together |
| Swagger / OpenAPI | Describes API endpoints and can provide an interactive API page |

## 13. How the services communicate

For a new water requirement, MS5 reads the field and equipment from MS2, checks permission in MS1, gets the crop and soil from MS3, and gets fresh weather from MS4. OpenFeign REST fits these reads because the request needs a current answer.

If a service is down, the operation returns an error. Authorization fails closed. Missing agronomic input returns 422. Required stale or unavailable weather returns 503. The user can fix the data and retry.

When a task is completed, MS5 saves completion and an outbox message in the same database transaction. An outbox is a small list of messages waiting to be sent. RabbitMQ delivers WaterConsumptionRecorded.v1 to MS6. MS6 checks eventId and taskId before storing the record. Sending the same event twice does not add water twice.

FarmRegistered.v1 goes from MS2 to MS1. It creates the first owner membership. The farm can be used after that membership is ready.

## 14. What works today and what is planned

| Already verified in this project | Planned design |
| --- | --- |
| Six independent Spring Boot projects | Business entities and domain methods |
| Java 21 builds and HTTP health startup tests | Farm CRUD, roles and invitations |
| Angular home page showing AquaWise Tunisia and hello | Keycloak and Gateway integration |
| Editable UML and API contracts | MySQL/MongoDB persistence and queries |
| Diagrams, report and presentation | Weather API, agronomic calculations and scheduling |
| Six service presenter issues created earlier | Eureka, Config, OpenFeign, RabbitMQ, Docker runtime and Swagger |

Startup health proves that a skeleton can run. It does not prove that business APIs or integrations are implemented. Every student still needs their own authentic contribution and rehearsal.

## 15. Run the project

Open C:/Users/ghada/webproject/AquaWise_Tunisia in VS Code. Use JDK 21, Maven 3.9+, Node 24 and npm. The earlier verification used workspace-local Java and Maven because system Java was 17. Install or select JDK 21 and Maven on your terminal before the defense.

Frontend commands, from the repository root

```powershell
cd Frontend
npm ci
npm start
```

Open http://localhost:4200. If dependencies are already installed, npm start is enough. The home page shows the project name and hello.

Use one separate terminal for each backend. From the repository root, choose one command pair below.

```powershell
# MS1 – User & Access Management (NEW)
mvn -f Backend/user-access-service/pom.xml clean verify
mvn -f Backend/user-access-service/pom.xml spring-boot:run

# MS2 – Farm & Field Management
mvn -f Backend/farm-field-service/pom.xml clean verify
mvn -f Backend/farm-field-service/pom.xml spring-boot:run

# MS3 – Crop & Soil Management
mvn -f Backend/crop-soil-service/pom.xml clean verify
mvn -f Backend/crop-soil-service/pom.xml spring-boot:run

# MS4 – Weather & Climate Intelligence
mvn -f Backend/weather-climate-service/pom.xml clean verify
mvn -f Backend/weather-climate-service/pom.xml spring-boot:run

# MS5 – Smart Irrigation Planning
mvn -f Backend/smart-irrigation-service/pom.xml clean verify
mvn -f Backend/smart-irrigation-service/pom.xml spring-boot:run

# MS6 – Water Consumption & Analytics
mvn -f Backend/water-consumption-analytics-service/pom.xml clean verify
mvn -f Backend/water-consumption-analytics-service/pom.xml spring-boot:run

```

Check health from another terminal.

```powershell
Invoke-RestMethod http://localhost:8081/actuator/health
```

Replace the port with 8082 through 8086 for the other services. A healthy skeleton returns status UP. Stop an app with Ctrl+C. Databases and messaging are not required for these skeleton health checks.

## 16. Important project files

| Path | What it contains |
| --- | --- |
| Backend/ | Six independent backend projects |
| Each pom.xml | Java version, libraries and Maven build setup |
| Each src/main/java/ | Main Spring Boot application class |
| Each application.properties | Service name, port and health configuration |
| Each src/test/java/ | HTTP startup test |
| Frontend/src/app/app.html | Current Angular home page |
| Documentation/Diagrams/ | Mermaid sources and exported SVGs |
| Documentation/API-Contracts/ | Planned REST operations and event payloads |
| Documentation/DATA-MODEL.md | Every class field, enum, relationship and rule |
| Documentation/Technical-Document/ | Technical design in Markdown and PDF |
| Documentation/Presentation/ | PowerPoint with speaker notes |
| Documentation/TEAM-PLAN.md | Presenter slots and issue links |
| Infrastructure/ | Planned integration environment description |
| README.md | Project map and startup commands |
| AGENTS.md and CONTRIBUTING.md | Team editing and contribution rules |
| VALIDATION1_STATUS.md | Previous build evidence and known open tasks |
| Documentation/SESSION4_DESIGN_REVIEW.md | Latest design review, changed-file inventory and code-preservation check |

## 17. Twenty likely questions

**1. What problem do you solve?**
We help farm teams plan irrigation and compare recorded water use with the plan.

**2. Why six microservices?**
Each has a clear data owner and one student can defend it. Communication adds complexity that we must manage.

**3. What does MS1 do?**
It owns profiles, farm memberships, invitations and assignments. Keycloak owns authentication credentials.

**4. Why no passwords in UserProfile?**
Keycloak stores credentials. Our service stores the external identity ID and application profile.

**5. Where is the farm owner stored?**
The OWNER FarmMembership is in MS1. MS2 stores physical farm data.

**6. How does a field relate to a farm?**
A field belongs to exactly one farm. A farm can have zero or many fields.

**7. Why are Pump and IrrigationSystem separate?**
A pump delivers water from a source. A system distributes water on a field. A gravity-fed system may need no pump.

**8. Why do we need PlantingSeason?**
A field grows different crops over time. The season gives the crop and dates for the requested estimate.

**9. What is Kc?**
It is a crop coefficient used as an input by an approved agronomic method. We have not implemented that method.

**10. What is the difference between an observation and a forecast?**
An observation records what was observed. A forecast predicts an explicit future interval.

**11. How do you detect stale weather?**
Check forecastIssuedAt, interval coverage, quality and the agreed maximum age.

**12. How does an estimate become work?**
WaterRequirement supports IrrigationPlan. An approved plan creates schedules. Each accepted schedule creates one task.

**13. What is a cross-service relationship?**
It is an ID reference verified by an API or event. There is no cross-service JPA association.

**14. Why use RabbitMQ?**
Task completion can finish while analytics is temporarily unavailable. The event is delivered later.

**15. What happens if the same event arrives twice?**
MS6 uses unique eventId and taskId. An identical replay does not increase totals.

**16. Why MongoDB for MS6?**
It fits immutable reporting documents and farm/time aggregations, and satisfies the advanced database requirement.

**17. Do the summary classes need database tables?**
ConsumptionSummary and EfficiencyReport are computed DTOs. The source records stay in MongoDB.

**18. Can variance prove water savings or agronomic efficiency?**
No. It compares measured and planned volumes. Verified savings and crop water efficiency require extra evidence.

**19. What is implemented now?**
Startup skeletons, health tests and the Angular placeholder. Business logic and platform integration are planned.

**20. What needs professor approval?**
Detailed rules, agronomic method, weather source/freshness, tariff policy and the simplifying ownership/scheduling assumptions.

## 18. Ten-minute presentation script

### 0:00–0:35 · Presenter 1 · slide 1

AquaWise Tunisia helps a farm team organize irrigation and keep a clear record of water use. Our users are farmers, managers, advisors and workers. We are presenting the Session 4 design. The six names are final, and the business rules are ready for review.

### 0:35–1:25 · Presenter 1 · slide 2

Imagine a vegetable farm in Nabeul. The manager registers a field. An advisor helps with crop and soil inputs. Fresh weather and equipment data support an estimate. The manager approves a plan and assigns the task. A worker records the measured water amount. The manager then reviews the result.

### 1:25–2:30 · Presenter 1 · slide 3

Angular is the browser page. Gateway will route requests, and Keycloak will handle sign-in. Each of our six Spring Boot services owns a private database. MS1 to MS5 use MySQL, and MS6 uses MongoDB. OpenFeign is planned for current data reads. RabbitMQ is planned for events. The green applications are initialized. The connecting infrastructure remains planned.

### 2:30–3:20 · Presenter 1 · slide 4

MS1 is User & Access Management. UserProfile links to Keycloak. FarmMembership gives a role on one farm. FarmInvitation handles joining, and WorkerAssignment links a worker to a task. Credentials stay in Keycloak. Access checks use the current farm membership.

### 3:20–4:10 · Presenter 2 · slide 5

MS2 is Farm & Field Management. Farm contains fields and owns water sources. A Pump draws from one source. IrrigationSystem connects field equipment to its water source and optional pump. We record area, available volume, flow rate and operational status. Permissions remain in MS1.

### 4:10–5:00 · Presenter 3 · slide 6

MS3 is Crop & Soil Management. Crop and CropVariety describe what is grown. PlantingSeason links the crop to a field and dates. GrowthStage provides crop parameters. SoilProfile describes the soil, while SoilMeasurement records dated moisture. The selected season must match the requested date.

### 5:00–5:50 · Presenter 4 · slide 7

MS4 is Weather & Climate Intelligence. WeatherProvider shows provenance. WeatherLocation gives coordinates. WeatherObservation records observed conditions, and WeatherForecast stores predicted intervals. ClimateAlert records a warning. We check issue time, validity and quality before using a forecast.

### 5:50–6:40 · Presenter 5 · slide 8

MS5 is Smart Irrigation Planning. WaterRequirement preserves the inputs and proposed amount. IrrigationPlan is reviewed and approved. IrrigationSchedule gives a time slot, and IrrigationTask records execution. IrrigationConstraint preserves check results. The calculation and operational rules are proposed design.

### 6:40–7:30 · Presenter 6 · slide 9

MS6 is Water Consumption & Analytics. WaterConsumptionRecord is the reporting copy of completed task evidence. WaterBudget sets an advisory target. WaterCostRecord stores price provenance. ConsumptionSummary and EfficiencyReport are computed reports. Variance compares measured volume with planned volume.

### 7:30–8:40 · Presenters 5 and 6 · slide 10

For a new estimate, MS5 reads farm, access, crop, soil and weather data through REST. Missing or stale required data blocks the estimate. At completion, MS5 saves task state and an outbox entry atomically. RabbitMQ delivers the event to MS6. Unique event and task IDs prevent duplicate accounting.

### 8:40–10:00 · Presenter 6 · slide 11

The six backend skeletons passed startup checks, and Angular shows our placeholder page. The models, contracts and diagrams describe planned behavior. Each student will make authentic contributions and defend one module. We ask for approval of the detailed model and assumptions. The open decisions include weather freshness, agronomic method, source capacity, reporting budgets and tariffs.

## 19. Emergency revision sheet

- MS1 = who can access the farm. Keycloak = sign-in and credentials.
- MS2 = physical farm, fields, sources, pumps and systems.
- MS3 = crop season, stages, soil and moisture measurements.
- MS4 = source, location, observations, forecasts and alerts.
- MS5 = requirement → reviewed plan → schedule → task.
- MS6 = processed consumption → budget/cost comparison → computed reports.
- One service owns each business fact. Other services store IDs or explicit event projections.
- REST asks for a current answer. RabbitMQ delivers durable events later.
- UUID identifies records. Enums restrict status. BigDecimal stores precise values.
- Kc, ET and rain are planned calculation inputs. We claim no implemented algorithm or verified saving.
- A failed access check blocks the action. Stale weather blocks the estimate. Duplicate events do not add usage twice.
- Health checks and the Angular placeholder work. The business workflow is planned.

Keep the [data dictionary](DATA-MODEL.md) open for field types and constraints. Keep the [review report](SESSION4_DESIGN_REVIEW.md) open for assumptions and remaining actions.
