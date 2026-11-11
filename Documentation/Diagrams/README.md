# Session 4 diagram index

The six official module names are final. Classes and communication paths are proposed designs. The diagrams do not imply implemented persistence or calculations.

| Module | Editable Mermaid | SVG export |
| --- | --- | --- |
| MS1 – User & Access Management (NEW) | [02-user-access-service.mmd](02-user-access-service.mmd) | [02-user-access-service.svg](02-user-access-service.svg) |
| MS2 – Farm & Field Management | [03-farm-field-service.mmd](03-farm-field-service.mmd) | [03-farm-field-service.svg](03-farm-field-service.svg) |
| MS3 – Crop & Soil Management | [04-crop-soil-service.mmd](04-crop-soil-service.mmd) | [04-crop-soil-service.svg](04-crop-soil-service.svg) |
| MS4 – Weather & Climate Intelligence | [05-weather-climate-service.mmd](05-weather-climate-service.mmd) | [05-weather-climate-service.svg](05-weather-climate-service.svg) |
| MS5 – Smart Irrigation Planning | [06-smart-irrigation-service.mmd](06-smart-irrigation-service.mmd) | [06-smart-irrigation-service.svg](06-smart-irrigation-service.svg) |
| MS6 – Water Consumption & Analytics | [07-water-consumption-analytics-service.mmd](07-water-consumption-analytics-service.mmd) | [07-water-consumption-analytics-service.svg](07-water-consumption-analytics-service.svg) |

[Overall architecture](01-architecture.svg) · [REST sequence](08-synchronous.svg) · [RabbitMQ sequence](09-asynchronous.svg) · [Farmer workflow](10-farmer-workflow.svg)

## Reading rules

Open each SVG in a browser and zoom for full detail. The Mermaid source is editable. Private attributes use minus signs, public planned methods use plus signs, and local associations show multiplicities. IrrigationPlan has composition ownership of its check results. Dashed class-diagram edges show computed report dependencies, with no persistent foreign key.

The [data dictionary](../DATA-MODEL.md) contains units, enum values, nullability rules, source-of-truth decisions and every relationship explanation. The [defense guide](../SESSION4_DEFENSE_GUIDE.md) explains them in simple English.

Architecture green nodes are initialized local applications. Databases, platform components and inter-service connections are planned. Gateway routing and discovery/config apply to all six modules. The REST access/scope matrix is in the [contracts](../API-Contracts/README.md).

The REST API box in the architecture is a visual grouping of the six existing service interfaces. Arrow labels describe which module performs the exchange.

[Presentation overview](11-presentation-architecture.svg) uses a compact view for projection. The full architecture and REST inventory provide service names, private-store ownership and individual communication paths.
