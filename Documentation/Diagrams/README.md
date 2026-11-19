# AquaWise Tunisia diagrams

## Global architecture

[Open the supplied global architecture image](01-global-architecture.png).

![Supplied AquaWise Tunisia system architecture](01-global-architecture.png)

The image is preserved as supplied by the team. Its MS2–MS5 labels, MS6 MongoDB choice, all-service RabbitMQ arrows and Gateway-to-Python route differ from the adopted six-service design. Reconcile those details before presenting it as the final architecture. The current class diagrams below use the adopted module names. The proposed design routes leaf screening through MS6, with database choices pending professor confirmation.

## Class diagrams

Proposed domain models for Validation 1, using the adopted six-microservice architecture. Open an SVG in a browser to inspect the diagram. Edit its matching Mermaid source to update the model.

| Module | Mermaid source | Diagram |
| --- | --- | --- |
| MS1 Farm & Plot Management | [Source](02-farm-plot-service.mmd) | [SVG](02-farm-plot-service.svg) |
| MS2 Agro-Environment | [Source](03-agro-environment-service.mmd) | [SVG](03-agro-environment-service.svg) |
| MS3 Crop Suitability & Seasons | [Source](04-crop-suitability-service.mmd) | [SVG](04-crop-suitability-service.svg) |
| MS4 Water Demand Estimates | [Source](05-water-demand-service.mmd) | [SVG](05-water-demand-service.svg) |
| MS5 Seasonal Water Budget & Supply | [Source](06-water-budget-service.mmd) | [SVG](06-water-budget-service.svg) |
| MS6 Irrigation Journal & Analytics | [Source](07-irrigation-journal-service.mmd) | [SVG](07-irrigation-journal-service.svg) |

Solid lines show entity associations and their multiplicities. Filled diamonds show composition. Dashed arrows show response or calculation dependencies. EnvironmentContext and SupplyStatus represent existing proposed API responses. DayComparison uses plan-day copies and irrigation records. These response and calculation classes have no persistence table.

The suffix optional marks a nullable attribute, and unique marks a uniqueness constraint. Projections are local event-derived copies. Optional entities require scope approval. Cross-service UUID references do not create foreign keys between service databases. The technical ProcessedEvent ledger and independent optional features retain their separate purposes.

These are design models. Their presence does not establish that business entities, APIs, databases or calculations have been implemented. Identifier/version details and professor approval remain part of the Validation 1 review.

## Communication and farmer workflow

| Diagram | Editable source | Browser export |
| --- | --- | --- |
| Synchronous REST sequence | [Mermaid](08-synchronous.mmd) | [SVG](08-synchronous.svg) |
| Asynchronous RabbitMQ events | [Mermaid](09-asynchronous.mmd) | [SVG](09-asynchronous.svg) |
| Main farmer workflow | [Mermaid](10-farmer-workflow.mmd) | [SVG](10-farmer-workflow.svg) |

These diagrams describe proposed communications and user flows for the adopted six-service architecture.

## Global UML use cases

[View the global UML use case diagram](15-global-use-cases.svg) or edit its [PlantUML source](15-global-use-cases.puml). It covers the single-owner farmer workflows across all six modules, including conditional storage projection, seasonal scenarios and optional leaf screening.

The [API contracts](../API-Contracts/README.md) document the proposed endpoints and event messages. [Design decisions](../REFERENCE-DECISIONS.md) identify unresolved questions and professor approvals. [Verification notes](../VERIFICATION.md) distinguish local migration tests from proposed business functionality.

## Report architecture overview

[Adopted six-service overview](01-architecture.svg) and its [editable source](01-architecture.mmd) accompany the technical report. This existing design is published for zoomable inspection. The supplied global architecture PNG above remains unchanged; its documented differences still require a design decision.

## MS2 planned alerts and notifications

The existing [MS2 handbook](../References/02_MS2_Agro_Environment_Student_Handbook.md#environmental-alerts-and-notifications-design-extension) is the canonical updated design. Diagram 03 includes planned AlertRule and EnvironmentalAlert attributes, a one-to-zero-or-more relationship and status/type enumerations. No alert class is implemented in the main Hello submission. Diagram 01 and the global use cases reflect this planned responsibility. Other module diagrams and the supplied global PNG are preserved.
