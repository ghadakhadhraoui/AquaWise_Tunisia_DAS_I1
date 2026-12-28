# Approved service UML and ownership map

This implementation keeps the six class-model boundaries approved on presentation pages 12–17. Attribute names below are the implemented persistence/API names; fields marked `ownerSub` are populated from the validated JWT subject and are never accepted from client input. IDs for entities use generated numeric keys unless shown as UUID.

## MS1 — Farm & Plot (`farm_db`)

```mermaid
classDiagram
  Farm "1" --> "0..*" Plot : contains
  Plot "1" --> "0..1" IrrigationSetup : configured by
  class Farm { Long id; String name; String governorate; String ownerSub }
  class Plot { Long id; Long farmId; Decimal areaM2; String coordinates; String ownerSub }
  class IrrigationSetup { Long id; Long plotId; String type; Decimal efficiency; String ownerSub }
```

MS1 owns farms, plots, and the irrigation type/efficiency used to calculate gross demand. It is the authoritative owner lookup for other services.

## MS2 — Agro-Environment (`environment_db`)

```mermaid
classDiagram
  PlotRef "1" --> "0..*" WeatherSnapshot : references by ID
  PlotRef "1" --> "0..*" ClimateSummary : references by ID
  PlotRef "1" --> "0..*" SoilObservation : references by ID
  class PlotRef { Long plotId }
  class WeatherSnapshot { Long id; Long plotId; String ownerSub; Instant fetchedAt; LocalDate forDate; Decimal et0Mm; String provider }
  class ClimateSummary { Long id; Long plotId; String ownerSub; Integer month; Decimal rainMm; String source; Instant recordedAt }
  class SoilObservation { Long id; Long plotId; String ownerSub; String texture; Decimal ph; String source; Instant observedAt }
```

`PlotRef` is a diagram-only external reference; MS2 does not own or foreign-key MS1 rows. `forDate` is an additive technical date key used to match ET₀ observations to requested estimate days. Source/provider is retained for provenance; stale observations are explicitly identified in responses.

## MS3 — Crop Suitability (`crop_db`)

```mermaid
classDiagram
  CropProfile "1" --> "1..*" KcStage : defines coefficients
  CropProfile "1" --> "0..*" Planting : used by
  CropProfile "1" --> "0..*" CropAssessment : assessed crop
  PlotRef "1" --> "0..*" Planting : references by ID
  PlotRef "1" --> "0..*" CropAssessment : assessed plot
  class CropProfile { Long id; String name; String source }
  class KcStage { Long id; Long cropId; String stage; Decimal kc }
  class Planting { Long id; Long plotId; Long cropId; String ownerSub; LocalDate plantedOn }
  class CropAssessment { Long id; Long cropId; Long plotId; String ownerSub; SuitabilityStatus status; String reason }
```

Suitability remains `UNKNOWN` until supported, verified requirements and crop evidence exist. `KcStage` is a sourced coefficient record; no default coefficient or fabricated suitability result is supplied.

## MS4 — Water Demand (`water_estimate_db`)

```mermaid
classDiagram
  WeekEstimate "1" --> "1..7" DailyEstimate : contains
  class WeekEstimate { UUID id; Long plotId; String ownerSub; LocalDate fromDate; LocalDate toDate; Decimal totalM3; Decimal areaM2; Long cropId; String cropName; String cropStage; Decimal kc; Decimal efficiency; Instant createdAt }
  class DailyEstimate { Long id; UUID weekEstimateId; Long plotId; String ownerSub; LocalDate date; Decimal et0Mm; Decimal etcMm; Decimal grossM3; Decimal netM3; String weatherProvider }
```

MS4 fetches plot area/setup from MS1, weather/ET₀ from MS2, and planted crop stage/Kc from MS3 through REST/OpenFeign. All inputs must exist for the requested dates. It computes `ETc = ET₀ × Kc`, `net m³ = ETc mm × area m² ÷ 1000`, then `gross m³ = net m³ ÷ efficiency`. It publishes versioned `water.plan.created` after persistence.

## MS5 — Water Budget (`supply_db`)

```mermaid
classDiagram
  WaterSource "1" --> "0..*" Delivery : receives
  WaterSource "1" --> "0..*" StorageReading : measured by
  class WaterSource { Long id; String ownerSub; String type; Decimal declaredM3 }
  class Delivery { Long id; Long sourceId; String ownerSub; LocalDate expectedOn; Decimal volumeM3 }
  class StorageReading { Long id; Long sourceId; String ownerSub; Instant asOf; Decimal volumeM3 }
  class ReceivedEvent { Long id; UUID eventId; String eventType; String businessKey; Long plotId; String ownerSub; LocalDate eventDate; Decimal volumeM3 }
```

`ReceivedEvent` is the idempotent event inbox used for MS4 plan and MS6 recorded irrigation events. Missing demand/supply amounts remain unknown; the service does not infer absent water volumes.

## MS6 — Irrigation Journal (`journal_db`)

```mermaid
classDiagram
  IrrigationRecord "1" --> "0..1" Difference : compared with plan
  PlotRef "1" --> "0..*" IrrigationRecord : references by ID
  PlotRef "1" --> "0..*" PlanDay : references by ID
  class IrrigationRecord { Long id; Long plotId; String ownerSub; LocalDate date; Decimal volumeM3 }
  class PlanDay { Long id; Long plotId; String ownerSub; LocalDate date; Decimal plannedM3; UUID estimateId }
  class Difference { Long id; Long irrigationRecordId; Decimal deltaM3; Boolean flagged; String ownerSub; Long plotId; LocalDate date }
  class LeafCheck { Long id; Long plotId; String ownerSub; String label; Instant takenAt; Boolean preliminary }
  class ReceivedEvent { Long id; UUID eventId; String eventType; String businessKey }
```

MS6 stores actual irrigation, consumes plan events, compares recorded volume with a matching planned day, and publishes versioned `irrigation.recorded`. The optional leaf-screening result is provisional and model availability is explicit. `PlotRef` is external; there is no cross-database relationship.

## Diagram fidelity and implementation extensions

The service boundaries, principal entities, APIs, responsibilities, communications, and team assignments follow approved presentation pages 9–23. Technical support fields in this implementation include owner keys for farmer scoping, provenance timestamps/source labels, event idempotency keys, and the MS2 `forDate` key. They do not create extra microservices or shared database ownership. The page 24 alternative architecture is excluded.
