# Session 4 data model

The six module names below are final. All classes, methods, constraints and APIs describe planned design. The running applications contain startup skeletons. Each class has private attributes. A plus sign in the diagram marks a proposed public operation. No passwords are stored.

## UML notation and persistence

UUID identifies an application record. String keycloakUserId is the external identity subject. BigDecimal carries precise quantities. LocalDate is a calendar date. Instant is a UTC time. Enums restrict values to the lists below.

Solid arrows are local associations with multiplicities. A filled diamond is used only for IrrigationPlan-owned IrrigationConstraint results. Dashed arrows are computed query dependencies and have no stored multiplicity or foreign key. Aggregation and inheritance are omitted because the current domain does not need them. Historical domain data is archived rather than cascading away.

Local relational IDs may be foreign keys inside one MySQL database. Cross-service IDs remain scalar values and are verified through the planned contracts. MongoDB references and uniqueness are enforced within MS6, without cross-database foreign keys.

## MS1 – User & Access Management (NEW)

Project user-access-service. Store MySQL mysql_users.

[Editable UML](Diagrams/02-user-access-service.mmd) · [SVG](Diagrams/02-user-access-service.svg) · [Contract](API-Contracts/user-access-service.md)

### UserProfile

Application profile linked to one Keycloak identity.

| Java type | Private attribute |
| --- | --- |
| UUID | userId |
| String | keycloakUserId |
| String | firstName |
| String | lastName |
| String | email |
| String | phoneNumber |
| Language | preferredLanguage |
| String | timeZone |
| AccountStatus | accountStatus |
| Instant | createdAt |
| Instant | updatedAt |
| Instant | lastLoginAt |

- changePreferences(Language language, String timeZone) void — planned domain operation
- isActive() Boolean — planned domain operation

Rules. keycloakUserId is unique. Keycloak owns credentials and verified identity claims. Phone and lastLoginAt are optional. Validate locale and IANA timeZone. Personal data retention needs review.

### FarmMembership

One user's current farm role and access state.

| Java type | Private attribute |
| --- | --- |
| UUID | membershipId |
| UUID | userId |
| UUID | farmId |
| AccessRole | role |
| MembershipStatus | status |
| Instant | joinedAt |
| Instant | revokedAt |

- revoke(Instant revokedAt) void — planned domain operation

Rules. Unique userId and farmId. One active OWNER membership per farm in the initial design. Owner transfer must preserve that invariant.

### FarmInvitation

A time-limited invitation to join a farm.

| Java type | Private attribute |
| --- | --- |
| UUID | invitationId |
| UUID | farmId |
| UUID | invitedByUserId |
| UUID | acceptedByUserId |
| String | invitedEmail |
| AccessRole | offeredRole |
| InvitationStatus | invitationStatus |
| String | tokenHash |
| Instant | createdAt |
| Instant | expiresAt |
| Instant | acceptedAt |

- accept(UUID acceptingUserId, Instant now) void — planned domain operation
- isExpired(Instant now) Boolean — planned domain operation

Rules. Store a hash of a random single-use token. expiresAt is after createdAt. Acceptance must match the verified email and update invitation and membership atomically inside MS1.

### WorkerAssignment

Assigns an existing farm worker to an MS5 task.

| Java type | Private attribute |
| --- | --- |
| UUID | assignmentId |
| UUID | membershipId |
| UUID | taskId |
| Instant | assignedAt |
| Instant | revokedAt |

- revoke(Instant revokedAt) void — planned domain operation

Rules. taskId is an external MS5 reference. One active assignee per task is proposed. Assignment requires an active WORKER membership and matching farm.

### Relationships

- UserProfile 1 → FarmMembership 0..*. A profile can have zero or many memberships. Each membership belongs to one profile.
- UserProfile 1 → FarmInvitation 0..*. A profile can create many invitations. Each invitation has exactly one inviter. acceptedByUserId is an optional local reference after acceptance.
- FarmMembership 1 → WorkerAssignment 0..*. A membership can receive many assignments. Every assignment belongs to one membership.

- UserProfile 0..1 → FarmInvitation 0..*. A profile can accept many invitations over time. Each invitation has zero or one accepting profile, recorded by acceptedByUserId.

### Enum values

| Type | Allowed values |
| --- | --- |
| Language | AR, FR, EN |
| AccountStatus | ACTIVE, SUSPENDED, ARCHIVED |
| AccessRole | OWNER, MANAGER, ADVISOR, WORKER |
| MembershipStatus | ACTIVE, REVOKED |
| InvitationStatus | PENDING, ACCEPTED, EXPIRED, REVOKED |

## MS2 – Farm & Field Management

Project farm-field-service. Store MySQL mysql_farms.

[Editable UML](Diagrams/03-farm-field-service.mmd) · [SVG](Diagrams/03-farm-field-service.svg) · [Contract](API-Contracts/farm-field-service.md)

### Farm

Physical farm registry. Access ownership is managed by MS1.

| Java type | Private attribute |
| --- | --- |
| UUID | farmId |
| String | name |
| String | description |
| String | governorate |
| String | delegation |
| BigDecimal | latitude |
| BigDecimal | longitude |
| BigDecimal | totalAreaHa |
| OperationalStatus | operationalStatus |
| Instant | createdAt |
| Instant | updatedAt |

- cultivatedAreaHa() BigDecimal — planned domain operation

Rules. Area is in hectares. Sum of active field areas cannot exceed totalAreaHa under the proposed non-overlapping field rule. cultivatedAreaHa is derived.

### Field

A plot in exactly one farm.

| Java type | Private attribute |
| --- | --- |
| UUID | fieldId |
| UUID | farmId |
| String | name |
| BigDecimal | fieldAreaHa |
| BigDecimal | latitude |
| BigDecimal | longitude |
| OperationalStatus | operationalStatus |
| Instant | createdAt |
| Instant | updatedAt |

- updateArea(BigDecimal fieldAreaHa) void — planned domain operation

Rules. fieldAreaHa > 0. Latitude is -90..90 and longitude is -180..180.

### WaterSource

Farm water source and timestamped available volume.

| Java type | Private attribute |
| --- | --- |
| UUID | waterSourceId |
| UUID | farmId |
| String | name |
| WaterSourceType | waterSourceType |
| BigDecimal | capacityM3 |
| BigDecimal | availableVolumeM3 |
| Instant | availabilityMeasuredAt |
| OperationalStatus | operationalStatus |
| Instant | createdAt |
| Instant | updatedAt |

- updateAvailability(BigDecimal volumeM3, Instant measuredAt) void — planned domain operation

Rules. 0 <= availableVolumeM3 <= capacityM3. A dated availability reading is a planning input.

### Pump

Pump attached to one farm water source.

| Java type | Private attribute |
| --- | --- |
| UUID | pumpId |
| UUID | farmId |
| UUID | waterSourceId |
| String | name |
| BigDecimal | flowRateM3H |
| BigDecimal | pumpPowerKw |
| OperationalStatus | operationalStatus |
| Instant | createdAt |
| Instant | updatedAt |

- isOperational() Boolean — planned domain operation

Rules. Flow rate is in cubic metres per hour. Power is in kW. Both are positive for an active pump. Source and pump must belong to the same farm.

### IrrigationSystem

Field equipment and its delivery efficiency assumption.

| Java type | Private attribute |
| --- | --- |
| UUID | irrigationSystemId |
| UUID | fieldId |
| UUID | waterSourceId |
| UUID | pumpId |
| IrrigationMethod | irrigationMethod |
| BigDecimal | flowRateM3H |
| BigDecimal | irrigationEfficiencyPercent |
| OperationalStatus | operationalStatus |
| Instant | createdAt |
| Instant | updatedAt |

- isOperational() Boolean — planned domain operation

Rules. 0 < irrigationEfficiencyPercent <= 100. flowRateM3H > 0. pumpId is optional for gravity-fed delivery. Field, source and optional pump must share a farm.

### Relationships

- Farm 1 → Field 0..*. A farm can have many fields. A field belongs to exactly one farm. Historical fields are archived.
- Farm 1 → WaterSource 0..*. A farm can own many water sources. Each source belongs to one farm.
- WaterSource 1 → Pump 0..*. A source can feed many pumps. Each pump draws from one source in this initial design.
- Field 1 → IrrigationSystem 0..*. A field can have many systems. Each system serves one field.
- WaterSource 1 → IrrigationSystem 0..*. A source can supply many systems. Each system has one source.
- Pump 0..1 → IrrigationSystem 0..*. A system may use one pump or gravity feed. One pump may support many systems, subject to concurrent capacity checks.

### Enum values

| Type | Allowed values |
| --- | --- |
| OperationalStatus | ACTIVE, MAINTENANCE, INACTIVE, ARCHIVED |
| WaterSourceType | WELL, RESERVOIR, NETWORK, RAINWATER |
| IrrigationMethod | DRIP, SPRINKLER, SURFACE |

## MS3 – Crop & Soil Management

Project crop-soil-service. Store MySQL mysql_cropsoil.

[Editable UML](Diagrams/04-crop-soil-service.mmd) · [SVG](Diagrams/04-crop-soil-service.svg) · [Contract](API-Contracts/crop-soil-service.md)

### Crop

Crop species catalogue.

| Java type | Private attribute |
| --- | --- |
| UUID | cropId |
| String | commonName |
| String | scientificName |
| Boolean | active |
| Instant | createdAt |
| Instant | updatedAt |

Rules. commonName is required. Scientific name is recorded when known.

### CropVariety

Optional cultivar detail for a crop.

| Java type | Private attribute |
| --- | --- |
| UUID | varietyId |
| UUID | cropId |
| String | varietyName |
| Integer | expectedCycleDays |
| Instant | createdAt |

Rules. expectedCycleDays > 0 when known. A variety belongs to one crop.

### PlantingSeason

A dated crop cycle for an external MS2 field.

| Java type | Private attribute |
| --- | --- |
| UUID | plantingSeasonId |
| UUID | fieldId |
| UUID | cropId |
| UUID | varietyId |
| UUID | growthStageId |
| UUID | soilProfileId |
| LocalDate | plantingDate |
| LocalDate | expectedHarvestDate |
| SeasonStatus | status |
| Instant | createdAt |
| Instant | updatedAt |

- changeGrowthStage(UUID growthStageId) void — planned domain operation

Rules. Harvest date follows planting date. Optional variety and growth stage must match the chosen crop. One active non-overlapping season per field is proposed.

### GrowthStage

Crop-specific stage parameters awaiting agronomic approval.

| Java type | Private attribute |
| --- | --- |
| UUID | growthStageId |
| UUID | cropId |
| String | stageName |
| Integer | sequenceNumber |
| BigDecimal | cropCoefficientKc |
| BigDecimal | rootDepthCm |
| Instant | updatedAt |

Rules. sequenceNumber >= 1. cropCoefficientKc >= 0 and rootDepthCm > 0. Values require an approved source and local agronomic review.

### SoilProfile

One active soil characterization for an external field.

| Java type | Private attribute |
| --- | --- |
| UUID | soilProfileId |
| UUID | fieldId |
| SoilTexture | soilTexture |
| BigDecimal | soilDepthCm |
| BigDecimal | fieldCapacityPercent |
| BigDecimal | permanentWiltingPointPercent |
| BigDecimal | infiltrationRateMmH |
| Instant | sampledAt |
| Instant | updatedAt |

- availableWaterCapacityMm() BigDecimal — planned domain operation

Rules. Percentages are volumetric 0..100 and field capacity exceeds permanent wilting point. Depth > 0. Infiltration >= 0. Derived water capacity requires consistent sampled depth.

### SoilMeasurement

A dated moisture measurement in a soil profile.

| Java type | Private attribute |
| --- | --- |
| UUID | measurementId |
| UUID | soilProfileId |
| BigDecimal | moisturePercent |
| BigDecimal | measurementDepthCm |
| MeasurementMethod | measurementMethod |
| Instant | measuredAt |
| String | sourceReference |

Rules. 0 <= moisturePercent <= 100. measurementDepthCm > 0 and <= profile depth. Record provenance for manual or sensor readings.

### Relationships

- Crop 1 → CropVariety 0..*. A crop can have many varieties. Each variety belongs to one crop.
- Crop 1 → GrowthStage 0..*. A crop can have many stage definitions. Each definition belongs to one crop. Missing definitions block planning.
- Crop 1 → PlantingSeason 0..*. A crop can appear in many seasons. Every season identifies one crop.
- CropVariety 0..1 → PlantingSeason 0..*. A season may identify a variety. Each variety can be used in many seasons.
- GrowthStage 0..1 → PlantingSeason 0..*. A season may have a current stage. The same stage definition can be used in many seasons.
- SoilProfile 0..1 → PlantingSeason 0..*. A season can reference one profile. A profile can support many seasons over time.
- SoilProfile 1 → SoilMeasurement 0..*. A soil profile can have many measurements. Each reading belongs to one profile.

### Enum values

| Type | Allowed values |
| --- | --- |
| SeasonStatus | PLANNED, ACTIVE, HARVESTED, CANCELLED |
| SoilTexture | SANDY, LOAMY, CLAYEY, SILTY, OTHER |
| MeasurementMethod | MANUAL, SENSOR, IMPORTED |

## MS4 – Weather & Climate Intelligence

Project weather-climate-service. Store MySQL mysql_weather.

[Editable UML](Diagrams/05-weather-climate-service.mmd) · [SVG](Diagrams/05-weather-climate-service.svg) · [Contract](API-Contracts/weather-climate-service.md)

### WeatherProvider

External weather source configuration and provenance.

| Java type | Private attribute |
| --- | --- |
| UUID | providerId |
| String | name |
| String | baseUrl |
| Boolean | enabled |
| Integer | freshnessMinutes |
| Instant | updatedAt |

Rules. freshnessMinutes > 0. Provider credentials are deployment secrets.

### WeatherLocation

Normalized coordinates used for weather queries.

| Java type | Private attribute |
| --- | --- |
| UUID | locationId |
| BigDecimal | latitude |
| BigDecimal | longitude |
| String | timeZone |
| Instant | createdAt |

Rules. Coordinates are WGS 84. timeZone is an IANA identifier. Field references remain in MS2.

### WeatherObservation

Actual observed weather for one location and provider.

| Java type | Private attribute |
| --- | --- |
| UUID | observationId |
| UUID | locationId |
| UUID | providerId |
| Instant | observationTime |
| Instant | receivedAt |
| BigDecimal | temperatureC |
| BigDecimal | humidityPercent |
| BigDecimal | precipitationMm |
| BigDecimal | windSpeedMs |
| BigDecimal | solarRadiationMjM2Day |
| BigDecimal | referenceEvapotranspirationMm |
| DataQualityStatus | dataQualityStatus |

Rules. Daily accumulated quantities use the provider location's local day, ending at observationTime. Humidity is 0..100. Precipitation, wind, radiation and ET are nonnegative. Missing metrics are nullable.

### WeatherForecast

Predicted weather for an explicit interval and issue time.

| Java type | Private attribute |
| --- | --- |
| UUID | forecastId |
| UUID | locationId |
| UUID | providerId |
| Instant | forecastIssuedAt |
| Instant | forecastTime |
| Instant | validUntil |
| BigDecimal | temperatureC |
| BigDecimal | humidityPercent |
| BigDecimal | precipitationMm |
| BigDecimal | windSpeedMs |
| BigDecimal | solarRadiationMjM2Day |
| BigDecimal | referenceEvapotranspirationMm |
| DataQualityStatus | dataQualityStatus |

- isFresh(Instant now, Integer maxAgeMinutes) Boolean — planned domain operation

Rules. forecastTime < validUntil. Rainfall and ET refer to that interval. Issued time and accepted quality gate planning. Required missing ET or rainfall blocks an estimate.

### ClimateAlert

Traceable weather warning for a location.

| Java type | Private attribute |
| --- | --- |
| UUID | alertId |
| UUID | providerId |
| UUID | locationId |
| AlertType | alertType |
| Severity | severity |
| String | message |
| Instant | issuedAt |
| Instant | validUntil |

- isActive(Instant now) Boolean — planned domain operation

Rules. issuedAt < validUntil. Provider provenance is mandatory. Locally inferred warnings need an approved rule and distinct provenance.

### Relationships

- WeatherProvider 1 → WeatherObservation 0..*. A provider can supply many observations. Every observation names one provider.
- WeatherLocation 1 → WeatherObservation 0..*. A location can have many observations. Each observation is for one location.
- WeatherProvider 1 → WeatherForecast 0..*. A provider can issue many forecasts. Each forecast has one provider.
- WeatherLocation 1 → WeatherForecast 0..*. A location can have many forecasts. Each forecast describes one location.
- WeatherProvider 1 → ClimateAlert 0..*. A provider can issue many alerts. Each alert names one provider.
- WeatherLocation 1 → ClimateAlert 0..*. A location can have many alerts. Each alert applies to one location in this initial design.

### Enum values

| Type | Allowed values |
| --- | --- |
| DataQualityStatus | ACCEPTED, INCOMPLETE, REJECTED |
| AlertType | HEAT, FROST, HEAVY_RAIN, STRONG_WIND |
| Severity | INFO, WARNING, CRITICAL |

## MS5 – Smart Irrigation Planning

Project smart-irrigation-service. Store MySQL mysql_irrigation.

[Editable UML](Diagrams/06-smart-irrigation-service.mmd) · [SVG](Diagrams/06-smart-irrigation-service.svg) · [Contract](API-Contracts/smart-irrigation-service.md)

### WaterRequirement

Auditable snapshot of the inputs and proposed water requirement.

| Java type | Private attribute |
| --- | --- |
| UUID | waterRequirementId |
| UUID | farmId |
| UUID | fieldId |
| UUID | plantingSeasonId |
| UUID | sourceForecastId |
| LocalDate | plannedDate |
| BigDecimal | cropCoefficientKc |
| BigDecimal | fieldAreaHa |
| String | soilInputSnapshot |
| BigDecimal | referenceEvapotranspirationMm |
| BigDecimal | effectiveRainfallMm |
| BigDecimal | netWaterRequirementMm |
| BigDecimal | grossWaterRequirementM3 |
| BigDecimal | irrigationEfficiencyPercent |
| Instant | calculatedAt |
| Instant | expiresAt |
| String | calculationMethodVersion |

- isExpired(Instant now) Boolean — planned domain operation

Rules. Quantities are nonnegative. 0 < efficiency <= 100. Calculation method requires professor and agronomic approval.

### IrrigationPlan

Manager-reviewed proposal based on a requirement.

| Java type | Private attribute |
| --- | --- |
| UUID | planId |
| UUID | waterRequirementId |
| BigDecimal | plannedVolumeM3 |
| PlanStatus | planStatus |
| Priority | priority |
| UUID | approvedByUserId |
| Instant | createdAt |
| Instant | approvedAt |

- approve(UUID userId, Instant now) void — planned domain operation

Rules. Approval requires a fresh requirement and current resource checks. approvedByUserId is an external MS1 identifier.

### IrrigationSchedule

A time slot on selected field equipment.

| Java type | Private attribute |
| --- | --- |
| UUID | scheduleId |
| UUID | planId |
| UUID | irrigationSystemId |
| Instant | scheduledStart |
| Instant | scheduledEnd |
| Integer | estimatedDurationMinutes |
| BigDecimal | plannedVolumeM3 |
| ScheduleStatus | scheduleStatus |

- reschedule(Instant start, Instant end) void — planned domain operation

Rules. Start < end. Duration > 0. Equipment is an MS2 reference. Concurrent flow and source availability must be checked atomically within the planning service's reservations.

### IrrigationTask

Operational state and completion measurement for a scheduled task.

| Java type | Private attribute |
| --- | --- |
| UUID | taskId |
| UUID | scheduleId |
| ExecutionStatus | executionStatus |
| Instant | actualStart |
| Instant | actualEnd |
| BigDecimal | measuredVolumeM3 |
| MeasurementMethod | measurementMethod |
| UUID | completedByUserId |
| Instant | updatedAt |

- start(Instant now) void — planned domain operation
- complete(BigDecimal measuredVolumeM3, MeasurementMethod method, Instant now) void — planned domain operation

Rules. Measurement is required for COMPLETED, otherwise nullable. End >= start. MS5 owns completion evidence. MS6 receives the measured result as a reporting projection.

### IrrigationConstraint

The result of one limit check for a plan.

| Java type | Private attribute |
| --- | --- |
| UUID | constraintId |
| UUID | planId |
| ConstraintType | constraintType |
| Boolean | passed |
| String | reason |
| Instant | checkedAt |

Rules. Required constraints must pass before approval. Store the checked resource value in the reason or structured check payload.

### Relationships

- WaterRequirement 1 → IrrigationPlan 0..1. A requirement may become one plan. Each plan is based on exactly one requirement.
- IrrigationPlan 1 → IrrigationSchedule 0..*. A draft plan may have no schedules. One plan can split the approved volume across several schedules. Each schedule belongs to one plan.
- IrrigationSchedule 1 → IrrigationTask 1. Each accepted schedule creates exactly one task. A task belongs to exactly one schedule. A new attempt uses a new schedule.
- IrrigationPlan 1 → IrrigationConstraint 0..*. A plan owns its check results. Checks have no independent lifecycle. Keep approved plans and their checks for audit.

### Enum values

| Type | Allowed values |
| --- | --- |
| PlanStatus | DRAFT, APPROVED, CANCELLED |
| Priority | LOW, NORMAL, HIGH |
| ScheduleStatus | SCHEDULED, CANCELLED, FINISHED |
| ExecutionStatus | PENDING, RUNNING, COMPLETED, CANCELLED |
| ConstraintType | SOURCE_VOLUME, FLOW_CAPACITY, WEATHER_FRESHNESS, INPUT_COMPLETENESS |
| MeasurementMethod | MANUAL, SENSOR, IMPORTED |

## MS6 – Water Consumption & Analytics

Project water-consumption-analytics-service. Store MongoDB mongo_analytics.

[Editable UML](Diagrams/07-water-consumption-analytics-service.mmd) · [SVG](Diagrams/07-water-consumption-analytics-service.svg) · [Contract](API-Contracts/water-consumption-analytics-service.md)

### WaterConsumptionRecord

Immutable reporting projection of a completed MS5 task.

| Java type | Private attribute |
| --- | --- |
| UUID | recordId |
| UUID | eventId |
| UUID | farmId |
| UUID | fieldId |
| UUID | taskId |
| BigDecimal | plannedVolumeM3 |
| BigDecimal | measuredVolumeM3 |
| MeasurementMethod | measurementMethod |
| Instant | recordedAt |
| Instant | occurredAt |

Rules. eventId and taskId are unique. This is the local analytics projection of MS5 completion evidence. Source correction needs a future versioned correction event.

### WaterBudget

An advisory volume allocation for reporting.

| Java type | Private attribute |
| --- | --- |
| UUID | budgetId |
| UUID | farmId |
| UUID | fieldId |
| LocalDate | periodStart |
| LocalDate | periodEnd |
| BigDecimal | allocatedVolumeM3 |
| Instant | createdAt |
| Instant | updatedAt |

Rules. allocatedVolumeM3 >= 0. fieldId is optional for a farm-wide budget. Reject overlapping budgets for the same scope. MS5 hard resource checks use MS2 inventory.

### ConsumptionSummary

Computed totals over processed consumption records. This is computed on demand and has no persistent primary key.

| Java type | Private attribute |
| --- | --- |
| UUID | farmId |
| UUID | fieldId |
| LocalDate | periodStart |
| LocalDate | periodEnd |
| BigDecimal | plannedVolumeM3 |
| BigDecimal | consumedVolumeM3 |
| Integer | recordCount |
| Instant | generatedAt |

Rules. Computed read DTO. consumedVolumeM3 is the sum of measuredVolumeM3 within the declared reporting time zone. Empty period yields zero totals.

### EfficiencyReport

Computed planning-variance and coverage report. This is computed on demand and has no persistent primary key.

| Java type | Private attribute |
| --- | --- |
| UUID | farmId |
| UUID | fieldId |
| LocalDate | periodStart |
| LocalDate | periodEnd |
| BigDecimal | varianceM3 |
| BigDecimal | variancePercent |
| BigDecimal | dataCoveragePercent |
| Instant | generatedAt |

Rules. varianceM3 = consumed minus planned. variancePercent = 100 * varianceM3 / planned when planned > 0, otherwise null. dataCoveragePercent describes priced records. Agronomic efficiency needs extra measurements and an approved method.

### WaterCostRecord

Optional price snapshot for one usage record.

| Java type | Private attribute |
| --- | --- |
| UUID | costRecordId |
| UUID | recordId |
| BigDecimal | tariffPerM3 |
| BigDecimal | totalCostTnd |
| String | tariffSource |
| LocalDate | tariffEffectiveDate |
| Instant | calculatedAt |

Rules. Tariff is TND per cubic metre. Round totalCostTnd to 3 fractional digits using an agreed rounding mode. No cost record means unpriced volume.

### Relationships

- WaterConsumptionRecord 1 → WaterCostRecord 0..1. A consumption record may have one cost snapshot. Each cost record prices exactly one consumption record.
- ConsumptionSummary → WaterConsumptionRecord (computed query). Each summary query may aggregate zero or many matching records. A record can be included in many different report queries. This is a query dependency, not a stored parent link.
- EfficiencyReport → ConsumptionSummary (computed query). Each variance report uses one computed summary for the same scope and period. A summary query can be reused by reports.
- ConsumptionSummary → WaterBudget (computed query). Each summary may be compared with one matching non-overlapping budget. A budget may be compared with many report queries. Matching uses scope and period.

### Enum values

| Type | Allowed values |
| --- | --- |
| MeasurementMethod | MANUAL, SENSOR, IMPORTED |

## Cross-service identity and ownership

| Reference | Origin | Resolution |
| --- | --- | --- |
| farmId | MS2 Farm | MS1 membership and invitation, MS5 estimate and MS6 budget/report store external IDs |
| fieldId | MS2 Field | MS3 seasons/soil, MS5 requirements and MS6 records store external IDs |
| plantingSeasonId | MS3 PlantingSeason | MS5 snapshots the selected dated season |
| sourceForecastId | MS4 WeatherForecast | MS5 preserves the selected input provenance |
| irrigationSystemId | MS2 IrrigationSystem | MS5 validates equipment scope and capacity before scheduling |
| taskId | MS5 IrrigationTask | MS1 assignments and MS6 event projections reference task scope |
| approvedByUserId / completedByUserId | MS1 UserProfile | MS5 records the authorized application user |

## Decisions requiring review

- One OWNER per farm, one active worker assignee per task, one active non-overlapping season per field and single-source pumps are simplifying assumptions.
- A farm may start with no fields. A crop may start with no stage definitions. Those gaps block the relevant planning operation.
- WaterSource availability is timestamped inventory input. Reservation concurrency and source refresh policy need approval. Estimates support decisions and do not actuate pumps.
- WaterBudget is advisory reporting allocation. MS5 checks physical availability and capacity from MS2.
- EfficiencyReport calculates planning variance. Actual agronomic efficiency requires additional observations and an approved metric. Avoid claiming measured savings.
- Weather provider, freshness thresholds, ET/rain interval conventions, agronomic calculation, soil sampling policy and tariff authority need approval.
- MS6 duplicates immutable completion facts as an event projection with explicit provenance. MS5 remains authoritative for operational completion. A correction event needs separate design.
- WaterConsumptionRecord, WaterBudget and WaterCostRecord are persistent MongoDB documents. ConsumptionSummary and EfficiencyReport are derived DTOs.
- Proposed MS6 indexes are unique eventId and taskId, farmId/occurredAt for usage, and unique recordId in WaterCostRecord. Prevent overlapping budget scopes through controlled writes.
- Proposed MySQL constraints include unique keycloakUserId; unique userId/farmId membership; unique active owner and assignee enforced transactionally; and local referential integrity.

The initial planning model uses one normalized daily WeatherForecast for the selected local day. sourceForecastId identifies that full interval. Missing full-day coverage blocks a requirement. Supporting several source intervals would require a later collection of forecast references. This is a proposed simplification.

## Nullability and history rules

IDs, required associations and server creation/update timestamps are populated when records are created. acceptedByUserId and acceptedAt are null until invitation acceptance. revokedAt is null while membership or assignment is active. UserProfile may be minimal during owner provisioning and personal attributes are synchronized from trusted identity data. PlantingSeason varietyId, growthStageId, soilProfileId and expectedHarvestDate may be unknown until entered. Planning requires the needed active stage and soil input. Optional pumpId supports gravity-fed delivery.

Actual execution times and measurements are null before the corresponding task transition. Forecast/observation metrics may be null when absent from the provider, but required estimate inputs must pass completeness checks. WaterBudget and report fieldId may be null for farm scope. variancePercent is null when the planned denominator is zero. totalCostTnd remains null for a report with unpriced volume. No agronomic efficiency percentage is inferred from volume variance.

WeatherLocation timeZone controls local daily normalization. MS6 reporting uses a configured reporting time zone, proposed as Africa/Tunis for this prototype. All persisted event timestamps remain UTC. Prices use TND per cubic metre. Rounding mode, retention and reporting periods require review.

The MS1 access response resolves local userId for MS5 approval/completion audit attributes. MS6 validates a field-budget target through MS2 field scope. dataCoveragePercent is null for an empty record set.
