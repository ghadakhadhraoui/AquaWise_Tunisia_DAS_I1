# Architecture

```mermaid
flowchart LR
  B[Browser<br/>Angular, port 4200] -->|login| K[Keycloak 8180]
  B -->|/api + token| G[API Gateway 18080]
  G -->|lb:// name| MS1[MS1 Farm and plot]
  G --> MS2[MS2 Weather, climate, soil]
  G --> MS3[MS3 Crops and plantings]
  G --> MS4[MS4 Water demand]
  G --> MS5[MS5 Water supply]
  G --> MS6[MS6 Irrigation journal]
  MS4 -->|events| R[(RabbitMQ)]
  MS6 -->|events| R
  R --> MS5
  R --> MS6
  MS6 -->|photo| PY[Python leaf service + ONNX]
  E[Eureka 8761] -.names and addresses.- G
  C[Config Server] -.shared settings.- MS4
```

Every service registers in Eureka and reads the Config Server. Only some lines are drawn.

| Part | Folder | Owner | Database | Job |
|---|---|---|---|---|
| MS1 | `Backend/farm-plot-service` | Yesmine Fattoum | `farm_db` | Farms, plots, irrigation method, efficiency, "is this plot yours?" |
| MS2 | `Backend/agro-environment-service` | Ghada Khadhraoui | `environment_db` | Forecast, ten past years, soil, weather alerts |
| MS3 | `Backend/crop-suitability-service` | Noor Al Yaqeen Babay | `crop_db` | FAO-56 crops, suitability checks, plantings, daily Kc |
| MS4 | `Backend/water-demand-service` | Omar Hlal | `water_estimate_db` | Water per day, week and season, with history |
| MS5 | `Backend/water-budget-service` | Emna Dridi | `supply_db` | Basins, deliveries, how long the water lasts |
| MS6 | `Backend/irrigation-journal-service` | Firas Hassine | `journal_db` | Water really applied, comparison with the plan, leaf checks |
| Python | `Backend/leaf-screening` | Team | none, MS6 keeps the results | Leaf colours, experimental disease suggestion |
| Gateway, Eureka, Config | `Backend/api-gateway`, `eureka-server`, `config-server` | Team | none | One entrance, names, shared settings |
| Site | `Frontend` | Team | none | Angular 21, light and dark theme |

## Rules that we follow

- **One database per service.** Each service has its own MySQL user, which can open only its own database (`Backend/init.sql`).
  A service that needs a value asks the owner through its API or receives an event.
- **Only the Gateway is public.** The ports of the services are not published by Docker.
- **The owner comes from the token**, never from the request body.
- **A missing value stays missing.** It is shown as unknown, never as zero.
- **Old results stay readable.** A saved seasonal estimate keeps its own inputs, so it does not need the other services later.

## Folders of MS4

`controller` (HTTP) → `service` (rules) → `calculator` (formulas), `client` (other services) and `repository` → `entity` (tables).
`messaging` sends events, `security` checks the token, `exception` turns errors into status codes, `config` holds Swagger,
RabbitMQ and metrics.

`Infrastructure/eureka-server` is an older copy. It is not built and not started.
