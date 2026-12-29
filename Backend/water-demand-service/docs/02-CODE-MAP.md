# 02 · MS4 Code Map

Base path: `Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/`

## Classes

| File | Purpose | Main methods | Depends on |
|---|---|---|---|
| `WaterDemandApplication.java` | Starts Spring Boot, enables Feign and scheduling | `main` | — |
| **controller/** | HTTP only: read request, call one service, return status | | |
| `WeeklyPlanController.java` | Weekly plan CRUD | `create` 201, `get`, `list`, `revisions`, `update` 200, `delete` 204, `owner(principal)` | WeeklyPlanService |
| `WaterPlanController.java` | One-day plan | `create` 201 | WaterPlanService |
| `WaterDemandController.java` | Preview | `preview` | WaterDemandPreviewService |
| `SeasonEstimateController.java` | Internal, for MS5 (hidden in Swagger) | `estimate` | SeasonEstimateService |
| `HelloController.java` | Public "is it alive" check | `hello` | — |
| **service/** | Business rules and order of the work | | |
| `WeeklyPlanService.java` | Validates, calls providers, calculates, saves, publishes | `create`, `get`, `ofPlot`, `revisions`, `update`, `delete`, `ownedPlan`, `fetch` | WeeklyPlanProvider, WeeklyPlanStore, PlanOutbox, calculator |
| `WeeklyPlanProvider.java` | Interface: the data needed from MS3/MS1/MS2 | `planting`, `plot`, `weather` | — |
| `WeeklyPlanMapper.java` | Entities → JSON answer, with totals | `toResponse` | entities, DTO |
| `WaterPlanService.java` | One-day plan: MS1 access, optional MS2 ET0, save + event | `create`, `checkAccess` | FarmPlotClient, ForecastEt0Service, repository, outbox |
| `ForecastEt0Service.java` | ET0 of one day from MS2, never invents a value | `find` | WeatherClient |
| `SeasonEstimateService.java` | Monthly scenario LOW/TYPICAL/HIGH | `estimate`, `pastEt0` | MS1/MS2/MS3 clients, calculator |
| `WaterDemandPreviewService.java` | Preview, maps bad input to 400 | `preview` | calculator |
| **calculator/** | Pure arithmetic | | |
| `WaterDemandCalculator.java` | FAO-56 formulas | `calculateETc`, `calculateCropUse`, `calculateGrossVolume`, `calculateDay`, `calculateMonth` | — |
| **client/** | Synchronous calls (OpenFeign + Eureka) | | |
| `ms1/FarmPlotClient.java` | MS1 contract | `getPlot`, `checkPlotAccess` | — |
| `ms2/WeatherClient.java` | MS2 daily forecast (contextId `ms2-weather`, 6 s) | `getDailyWeather` | — |
| `ms2/ClimateClient.java` | MS2 climate (contextId `ms2-climate`, 16 s) | `getHistoricalClimate` | — |
| `ms3/CropSuitabilityClient.java` | MS3 contract | `getPlanting`, `getDailyKc` | — |
| `FeignWeeklyPlanProvider.java` | Implements WeeklyPlanProvider, forwards token, checks answers | `planting`, `plot`, `weather`, `bearer`, `call` | the 3 clients |
| **repository/** | Database access | | |
| `WeeklyPlanStore.java` | Weekly plan tables, one transaction per save | `save`, `findPlan`, `latest`, `allRevisions`, `delete`, `plansOfPlot` | EntityManager, PlanOutbox |
| `WaterPlanRepository.java` | Spring Data for `water_plan` | inherited | — |
| `PlanEventRepository.java` | Spring Data for `plan_event` | `findTop50ByPublishedFalse...` | — |
| **entity/** | JPA tables | `WeekPlan`, `WeekEstimate`, `DailyEstimate`, `WaterPlan`, `PlanEvent` | — |
| **dto/request/** | Input JSON | `WeeklyPlanRequest`, `WeeklyPlanUpdateRequest`, `WaterPlanRequest`, `SeasonEstimateRequest`, `SeasonScenario` | — |
| **dto/response/** | Output JSON | `WeeklyPlanResponse`, `WaterPlanResponse`, `WaterDemandPreviewResponse`, `SeasonEstimateResponse`, `ApiError` | — |
| **messaging/** | Asynchronous messages | | |
| `event/WaterPlanEvent.java` | Event JSON (schemaVersion 1) | `saved`, `deleted` | — |
| `publisher/PlanOutbox.java` | Outbox: save event, publish after commit, retry every 20 s | `add`, `send`, `sendAgain` | PlanEventRepository, RabbitTemplate |
| **config/** | `OpenApiConfig` (Swagger, bearer), `RabbitConfig` (exchange `aquawise.events`) | | |
| **security/** | `SecurityConfig` (rules, JSON 401/403), `KeycloakRoleConverter` (`realm_access.roles` → `ROLE_*`) | | |
| **exception/** | `ApiException` (status + code), `ProviderException` (provider failure kind), `WeeklyPlanExceptionHandler` | | |

## Tests (`src/test/java/tn/aquawise/waterdemand/`)

| Test | Type | What it proves |
|---|---|---|
| `calculator/WaterDemandCalculatorTest` | Unit | Formulas, negative/NaN/zero inputs |
| `service/WaterPlanForecastTest` | Unit (Mockito) | MS2 ET0, manual ET0, missing ET0, no coordinates, RabbitMQ down |
| `service/SeasonEstimatesTest` | Unit (Mockito) | LOW/TYPICAL/HIGH numbers, partial month, unknown efficiency |
| `messaging/publisher/PlanOutboxTest` | Unit (Mockito) | Routing keys, publish, retry keeps order |
| `integration/WeeklyPlanIntegrationTest` | Spring + H2, provider mocked | CRUD, revisions, rollback, concurrency, ownership, event JSON |
| `integration/FeignWeeklyPlanHttpTest` | Spring + H2 + **3 real HTTP mock servers** + signed JWT | Feign by service name, token forwarding, 401/403/404/422/503, timeout, redirect |
| `integration/SecurityRulesTest` | Spring + real filter chain + signed JWT | public paths, 401, expired/foreign token, 403 without `farmer` |
| `WaterDemandApplicationTest` | Spring Boot on a random port | `/actuator/health` is UP |

## Old path → new path

| Old (commit 29bcdae) | New |
|---|---|
| `ApiSecurity.java` + `config/WeeklySecurity.java` | `security/SecurityConfig.java` + `security/KeycloakRoleConverter.java` |
| `Controller.java` | `controller/HelloController.java` |
| `ForecastEt0.java` (client + service) | `client/ms2/WeatherClient.java` + `service/ForecastEt0Service.java` |
| `PlanOutbox.java` (entity + repository + publisher) | `entity/PlanEvent.java`, `repository/PlanEventRepository.java`, `messaging/publisher/PlanOutbox.java`, `messaging/event/WaterPlanEvent.java` |
| `SeasonEstimates.java` (3 clients + service + controller) | `client/ms*/…`, `service/SeasonEstimateService.java`, `controller/SeasonEstimateController.java`, `dto/…/Season*`, math → `calculator/WaterDemandCalculator.calculateMonth` |
| `WaterPlanService.java` (client + entity + repo + service + controller + exchange bean) | `client/ms1/FarmPlotClient.java`, `entity/WaterPlan.java`, `repository/WaterPlanRepository.java`, `service/WaterPlanService.java`, `controller/WaterPlanController.java`, `config/RabbitConfig.java`, `dto/…/WaterPlan*` |
| `controller/WaterDemandController.java` (math inside) | same file (HTTP only) + `service/WaterDemandPreviewService.java` + `dto/response/WaterDemandPreviewResponse.java` |
| `weekly/WeeklyPlan.java` | `dto/response/WeeklyPlanResponse.java`, `dto/request/WeeklyPlanRequest.java`, `dto/response/ApiError.java` |
| `weekly/PlanIdentity.java` | `entity/WeekPlan.java` (table name unchanged: `week_plan`) |
| `weekly/WeekEstimate.java`, `weekly/DailyEstimate.java` | `entity/…` (same tables) |
| `weekly/WeeklyPlanStore.java` | `repository/WeeklyPlanStore.java` (returns entities) + `service/WeeklyPlanMapper.java` |
| `weekly/WeeklyPlanService.java`, `weekly/WeeklyPlanProvider.java` | `service/…` |
| `weekly/WeeklyPlanController.java` | `controller/WeeklyPlanController.java` |
| `weekly/WeeklyPlanException.java`, `weekly/WeeklyPlanErrors.java` | `exception/ApiException.java`, `exception/WeeklyPlanExceptionHandler.java` |
| `WeeklyPlanProvider.Failure` / `FailureKind` | `exception/ProviderException` / `ProviderException.Kind` |
| `weekly/feign/*Client.java` (3) + `PlanFarmClient`, `ForecastClient`, `Season*Client` (4) | `client/ms1/FarmPlotClient`, `client/ms2/WeatherClient`, `client/ms2/ClimateClient`, `client/ms3/CropSuitabilityClient` |
| `weekly/feign/FeignWeeklyPlanProvider.java` | `client/FeignWeeklyPlanProvider.java` |
| Feign contextIds `weekly-weather`, `ms2-agro-environment` / `season-climate` | `ms2-weather` / `ms2-climate` |
| tests `weekly/…`, `weekly/feign/…` | `integration/…`; `WaterPlanForecastTest`, `SeasonEstimatesTest` → `service/` |
