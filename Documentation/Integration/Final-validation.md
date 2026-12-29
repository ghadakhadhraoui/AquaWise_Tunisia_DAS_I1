# AquaWise | Final validation

Use the integrated Backend and Frontend. The code under implementation contains earlier standalone versions.

[Observed validation results](Validation-results.md)

## Start the presentation

From the repository root in PowerShell 7 with Docker Desktop running, use the following commands.

```powershell
docker compose -f Backend/docker-compose.yml up -d --build --wait --wait-timeout 600
./scripts/Test-DockerStack.ps1
./scripts/Test-FinalReadiness.ps1
```

Open [My Farm](http://localhost:4200/my-farm), [Eureka](http://localhost:8761), [RabbitMQ queues](http://localhost:15672/#/queues) and [MS1 Swagger](http://localhost:18080/ms1/swagger-ui/index.html). Replace ms1 with ms2 through ms6 for the other contracts. Authenticate with a local classroom account from Documentation/aquawise-realm.json. Never project passwords, access tokens or full container environment variables.

```mermaid
flowchart LR
    A[Angular and Nginx] --> G[Spring Cloud Gateway]
    K[Keycloak] --> G
    G --> E[Eureka discovery]
    G --> M1[MS1 Farm]
    G --> M2[MS2 Environment]
    G --> M3[MS3 Crops]
    G --> M4[MS4 Demand]
    G --> M5[MS5 Supply]
    G --> M6[MS6 Journal]
    M1 --> F[(farm_db)]
    M2 --> D[(environment_db)]
    M3 --> C[(crop_db)]
    M4 --> W[(water_estimate_db)]
    M5 --> S[(supply_db)]
    M6 --> J[(journal_db)]
    M2 --> O[Open-Meteo and ISRIC]
    M6 --> L[Leaf screening]
    M4 --> Q[RabbitMQ]
    M6 --> Q
    Q --> M5
    Q --> M6
```

Each service uses a dedicated account and schema on one MySQL server. Config Server provides shared properties to the six Spring clients. The Gateway strips the service prefix. Internal endpoints are reserved for service calls and intentionally excluded from public Swagger. The service-to-service calls below use discovery and token forwarding. Scheduled forecast checks use a separate MS1 ownership check with a credential shared only with MS2.

## A twelve-minute walkthrough

1. **Platform, one minute.** Show the healthy containers, registered services and Gateway. In the browser Network panel, filter on /api/ms. Explain that Nginx removes /api and forwards requests to the Gateway. Show the queue counters before writing.
2. **MS1, two minutes.** Use a new classroom farm or the existing Kairouan plot. Click the map to select coordinates, review the fields, and save 5,000 m². Optional device location requires permission. Tiles come from OpenStreetMap and reveal the viewed area to the tile provider. Stored farm names are rendered as text. Add a 1,000 m² plot with 80% efficiency. Attempt another 4,500 m² and show HTTP 409. Set drip efficiency in Season & Supply. Blue points are saved farms, orange is the draft.
3. **MS2, two minutes.** Select the plot. Show the weather date, forecast, soil source and distance. SoilGrids is a model estimate. Current conditions evaluate observations. Forecast alerts check future days. Create a temporary threshold below a forecast maximum, run the check, inspect notifications, then disable the rule. Weather and soil require internet access. Unknown values must stay unknown.
4. **MS3, one minute.** Choose tomato in Crop Advisor. Check the date, climate and pH before planting. Explain a warning and register only a test planting. A plot can have one active planting. For a deterministic favourable example show CropRulesTest.favourableConditionsAndNewSchedules. It uses controlled inputs of 24 °C and pH 6.5 during the planting window. Never describe this fixture as a live reading.
5. **MS4, two minutes.** Compute the week. Show the MS3 daily crop coefficient, MS2 ET₀ and MS1 area and efficiency. Crop use in m³ equals ET₀ in mm times Kc times area in m² divided by 1,000. Gross demand divides that result by efficiency as a fraction. Forecast rain is contextual. The two water-plan queues should both receive a message. Save a daily plan and verify the latest applicable plan in the journal.
6. **MS5, one minute.** Add a 200 m³ basin with 100 m³ in it. Schedule 10 m³, compare expected and confirmed availability, then confirm receipt. Open seasonal estimates and explain the low, typical and high scenarios.
7. **MS6, two minutes.** Record 2 m³ today. Match the journal ID to the MS5 receipt and refresh the budget. With no other activity the stock is 108 m³. The record replaces planned use on that plot and day. A new basin reading already includes earlier activities. Show an unknown quantity separately from zero. On a disposable farm, declare a low reading and inspect the first uncovered day and overdue deliveries.
8. **Leaf and access controls, one minute.** Show colour screening first. For an explicitly labelled laboratory demonstration select tomato or bell pepper and opt in. Explain the [measured limitations](../../Backend/leaf-screening/RESULTS.md). Show a rejected anonymous request and the second farmer denial.

## Sequence to explain

```mermaid
sequenceDiagram
    participant F as Farmer via Gateway
    participant A as MS1
    participant B as MS2
    participant C as MS3
    participant D as MS4
    participant Q as RabbitMQ
    participant E as MS5
    participant J as MS6
    F->>A: Save farm and plot
    F->>B: Weather and soil
    B->>A: Check owner and coordinates
    F->>C: Assess and register crop
    C->>A: Verify plot
    C->>B: Soil and climate
    F->>D: Save weekly estimate
    D->>C: Daily Kc
    D->>A: Area and efficiency
    D->>B: Daily ET₀
    D->>Q: Plan event
    Q-->>E: Demand projection
    Q-->>J: Journal comparison
    F->>J: Save actual use
    J->>Q: Irrigation event
    Q-->>E: Update stock once
    F->>E: Verify matching receipt
```

## Repeatable checks

Run the root Maven tests with `./mvnw.cmd -B -ntp test`. RealWeatherTest simulates a provider failure with a controlled HTTP server. WaterSupplyTest delivers the same broker payload twice. JournalContextTest covers out-of-order plans and shortened revisions.

The following commands are intended for a **fresh disposable project**. The scenario writes farm data and pauses only its MS5 container. Use a free port set and do not use an existing validation project with data you need. The ordinary stack is stopped temporarily with its volumes preserved. Use the same local credentials and standard Compose file.

```powershell
docker compose -f Backend/docker-compose.yml stop
docker compose -p aquawise-validation -f Backend/docker-compose.yml up -d --build --wait --wait-timeout 600
./scripts/Test-FarmerScenario.ps1
docker compose -p aquawise-validation -f Backend/docker-compose.yml down
docker compose -f Backend/docker-compose.yml up -d --wait --wait-timeout 600
```

The example leaves the disposable volumes intact for inspection. To run the scenario repeatedly, omit the down step between runs. A repeat creates a separate farm with a unique suffix. The test expects current weather, public provider access and the local classroom realm. Do not use the script against a shared deployment.
