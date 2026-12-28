# Team responsibilities

| Member | Service and approved model | Main responsibility and API | Dependencies / shared work |
|---|---|---|---|
| Yesmine Fattoum | MS1 Farm & Plot: Farm, Plot, IrrigationSetup | Farm and plot CRUD; `POST /api/v1/farms`; owner checks | Supplies plot area and irrigation setup to MS4; shared Angular, security, messaging, Docker, Git, testing |
| Ghada Khadhraoui | MS2 Agro-Environment: WeatherSnapshot, ClimateSummary, SoilObservation | Dated sourced weather/ET₀, rainfall and soil; `GET /api/v1/environment/plots/{id}` | Supplies ET₀ to MS4; shared Angular, security, messaging, Docker, Git, testing |
| Noor Al Yaqeen Babay | MS3 Crop Suitability: CropProfile, KcStage, CropAssessment, Planting | Crop catalogue, planting and transparent suitability assessment; `POST /api/v1/crop-assessments` | Supplies crop stage/Kc to MS4; shared Angular, security, messaging, Docker, Git, testing |
| Omar Ahlal Hadea | MS4 Water Demand: WeekEstimate, SeasonalEstimate, DailyEstimate | Sole water-demand calculation; `POST /api/v1/water-estimates/week` | Calls MS1/MS2/MS3 with OpenFeign; publishes water plan to MS5/MS6; shared work |
| Emna Dridi | MS5 Water Budget: WaterSource, ScenarioBudget, Delivery, StorageReading | Supply records and seasonal comparison; `GET /api/v1/seasonal-water-budget` | Reads estimates via MS4 API and consumes plan/irrigation events; shared work |
| Firas Hassine | MS6 Irrigation Journal: IrrigationRecord, PlanDay, Difference, optional LeafCheck | Actual irrigation and plan comparison; `POST /api/v1/irrigation-records` | Consumes water plans, publishes recorded irrigation, optionally calls FastAPI; shared work |

All six members participate in Angular, Keycloak/security, RabbitMQ integration, Docker, Git collaboration, testing, and demonstration preparation. Each owner documents and explains their service, schema, APIs, tests, and integration points; every member should also be able to explain the six-service architecture.
