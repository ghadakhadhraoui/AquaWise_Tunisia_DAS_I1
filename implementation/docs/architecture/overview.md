# Approved system architecture

The service inventory, UML, APIs, ownership, and team roles in this document follow the approved presentation pages 9–23 and the project brief. Page 24 shows an alternative architecture and is not used as an implementation specification.

```mermaid
flowchart LR
  Farmer --> Angular --> Gateway[Spring Cloud Gateway]
  Keycloak -. JWT .-> Angular
  Keycloak -. validates JWT .-> Gateway
  Gateway --> MS1[MS1 Farm & Plot]
  Gateway --> MS2[MS2 Agro-Environment]
  Gateway --> MS3[MS3 Crop Suitability]
  Gateway --> MS4[MS4 Water Demand]
  Gateway --> MS5[MS5 Water Budget]
  Gateway --> MS6[MS6 Irrigation Journal]
  MS1 --- DB1[(farm_db)]
  MS2 --- DB2[(environment_db)]
  MS3 --- DB3[(crop_db)]
  MS4 --- DB4[(water_estimate_db)]
  MS5 --- DB5[(supply_db)]
  MS6 --- DB6[(journal_db)]
  Eureka -. discovery .-> Gateway
  Eureka -. discovery .-> MS1
  Eureka -. discovery .-> MS2
  Eureka -. discovery .-> MS3
  Eureka -. discovery .-> MS4
  Eureka -. discovery .-> MS5
  Eureka -. discovery .-> MS6
  Config[Spring Cloud Config] -. config .-> MS1
  Config -. config .-> MS2
  Config -. config .-> MS3
  Config -. config .-> MS4
  Config -. config .-> MS5
  Config -. config .-> MS6
  MS4 -->|REST / OpenFeign| MS1
  MS4 -->|REST / OpenFeign| MS2
  MS4 -->|REST / OpenFeign| MS3
  MS4 -->|water.plan.created| RabbitMQ
  RabbitMQ --> MS5
  RabbitMQ --> MS6
  MS6 -->|irrigation.recorded| RabbitMQ
  MS6 -. optional image screen .-> FastAPI[FastAPI leaf boundary]
```

## Responsibilities

- **Angular:** single responsive farmer application. Its APIs use the Gateway, not service ports.
- **Keycloak:** login and token issuance; each backend still checks its farmer data scope.
- **Gateway:** authenticated API entry point and route dispatch through service discovery.
- **Eureka:** registers the Gateway and the six independently deployed services.
- **Config Server:** serves shared non-secret configuration from `config-repo/`; per-service defaults remain alongside the service.
- **RabbitMQ:** asynchronous, versioned plan and irrigation events.
- **OpenFeign:** synchronous MS4 requests to MS1–MS3; the signed-in user’s bearer token is forwarded so each source service enforces ownership.
- **MySQL:** six isolated databases. No service reads or writes another service’s database.
- **FastAPI:** optional shared leaf-image boundary called by MS6. It is not a seventh Spring service and currently returns unavailable because no verified model is supplied.
- **Docker Compose:** local deployment and dependency health ordering.

## Ownership boundary

MS1 is the authority for farm ownership. Every service scopes farmer-specific records by the verified JWT subject (`ownerSub`) and returns only the caller’s records. MS4 obtains plot details from MS1 through an authenticated REST call. The environmental, crop, water, budget, and journal services never join against MS1’s tables.

## Data states

An absent amount remains `null`/unknown. Staleness is a separate field/condition. MS4 produces no estimate when required observations or coefficients are unavailable. Demonstration values must carry an explicit demonstration source/provider label and must not be represented as live.
