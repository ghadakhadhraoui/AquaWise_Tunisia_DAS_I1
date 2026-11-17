# Validation 1 diagrams

All diagrams describe PROPOSED business design. The six Java projects implement hello and health only. Open SVG files in a browser and zoom for field details; Mermaid sources remain editable. Class associations carry multiplicities without descriptive arrow labels. Optional entities, event projections and calculated DTOs are marked explicitly. See DATA-MODEL.md and REFERENCE-DECISIONS.md in the parent folder for proposed keys and unresolved versions.

| Diagram | Editable source | Browser export |
| --- | --- | --- |
| 01-architecture | [01-architecture.mmd](01-architecture.mmd) | [SVG](01-architecture.svg) |
| 02-farm-plot-service | [02-farm-plot-service.mmd](02-farm-plot-service.mmd) | [SVG](02-farm-plot-service.svg) |
| 03-agro-environment-service | [03-agro-environment-service.mmd](03-agro-environment-service.mmd) | [SVG](03-agro-environment-service.svg) |
| 04-crop-suitability-service | [04-crop-suitability-service.mmd](04-crop-suitability-service.mmd) | [SVG](04-crop-suitability-service.svg) |
| 05-water-demand-service | [05-water-demand-service.mmd](05-water-demand-service.mmd) | [SVG](05-water-demand-service.svg) |
| 06-water-budget-service | [06-water-budget-service.mmd](06-water-budget-service.mmd) | [SVG](06-water-budget-service.svg) |
| 07-irrigation-journal-service | [07-irrigation-journal-service.mmd](07-irrigation-journal-service.mmd) | [SVG](07-irrigation-journal-service.svg) |
| 08-synchronous | [08-synchronous.mmd](08-synchronous.mmd) | [SVG](08-synchronous.svg) |
| 09-asynchronous | [09-asynchronous.mmd](09-asynchronous.mmd) | [SVG](09-asynchronous.svg) |
| 10-farmer-workflow | [10-farmer-workflow.mmd](10-farmer-workflow.mmd) | [SVG](10-farmer-workflow.svg) |
| 11-python-integration | [11-python-integration.mmd](11-python-integration.mmd) | [SVG](11-python-integration.svg) |
| 12-presentation-architecture | [12-presentation-architecture.mmd](12-presentation-architecture.mmd) | [SVG](12-presentation-architecture.svg) |
| 13-rest-dependencies | [13-rest-dependencies.mmd](13-rest-dependencies.mmd) | [SVG](13-rest-dependencies.svg) |
| 14-water-demand-overview | [14-water-demand-overview.mmd](14-water-demand-overview.mmd) | [SVG](14-water-demand-overview.svg) |

The complete runtime architecture shows platform components, service-owned databases, broker and shared Python. Diagram 13 provides the full acyclic REST call graph. Diagram 08 shows the week-estimate sequence; diagram 09 shows event fan-out and duplicate protection. Diagram 11 shows the proposed owner-checked MS6/Python flow. Diagram 12 is a compact view for slides. Diagram 14 is an MS4 presentation overview with selected fields; diagram 05 contains the full class model.

In diagram 01, every service registers with Eureka and reads Config Server settings. Dashed links to those components are unlabeled for legibility. Each Java service validates JWTs using Keycloak public keys. Diagram 01 uses a proposed Docker Compose boundary, not a runtime Docker service. The shared Python advanced-database decision is pending. Databases and infrastructure are not initialized merely because they appear here.

All 14 sources rendered successfully in Mermaid with Edge. SVG roots were parsed, and exports were visually reviewed. Earlier diagrams remain recoverable in Git history and the migration checkpoint.

## Global UML use case diagram

[Editable PlantUML source](15-global-use-cases.puml) and [global SVG](15-global-use-cases.svg) cover the main farmer workflows across all six modules. The farmer is the single owner actor. Keycloak and Open-Meteo are supporting external actors. Shared Python is an internal subsystem. The storage projection extends supply-status viewing conditionally; seasonal budget includes MS4 seasonal demand; optional screening includes proposed Python classification. These are proposed use cases, with scope limits on the diagram.

There are now fifteen diagram pairs: fourteen Mermaid/SVG pairs and one PlantUML/SVG pair. The original farmer workflow is an activity view and is retained alongside the UML use case view. The six complete class diagrams are 02 through 07. Diagram 14 is a selected-field presentation overview and does not replace the full MS4 class diagram.

## Response and calculation connections

Solid relationships retain the existing entity associations, compositions and multiplicities. Dashed arrows are UML dependencies. EnvironmentContext is a response DTO for the already proposed environment endpoint; it assembles weather, historical climate, private soil and optional map data. SupplyStatus is the calculated response already described by the supply-status contract; it uses source, deliveries, storage readings, daily plans and recorded-use copies. DayComparison uses plan-day copies and irrigation records for the same plot/day.

The two response-class names make those existing contract representations explicit in UML. They add no persistent entity, endpoint or executable class. Only their existing plotId/farmId identifiers are shown; response content is represented through the dependency arrows and documented contracts. Dashed dependencies carry no ownership multiplicity. ProcessedEvent remains a separate technical idempotency ledger. ScenarioBudget and optional LeafCheck retain their separate purposes. There is no documented association to invent between these records and unrelated entities.
