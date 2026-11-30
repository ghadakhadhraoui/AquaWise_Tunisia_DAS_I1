# AquaWise

AquaWise is an agricultural water decision-support platform for the AWD 2026–2027 project. The approved implementation is six independently owned Spring Boot microservices, each with a separate MySQL database. The optional FastAPI leaf-screening boundary is shared support, not a seventh Java service.

The architecture implemented here follows pages 9–23 of the approved presentation and the project brief. Page 24 is an alternative diagram and does not define this implementation.

## Start locally

Requirements: Docker Desktop with Compose v2, Git, and a browser. Direct Java/Maven and Node installations are optional because Compose builds the backend and frontend containers.

1. Copy `.env.example` to `.env` and replace every `replace-...` value with a local development-only password. Do not commit `.env`.
2. Start the platform from this directory:

   ```powershell
   docker compose up --build -d
   ```

3. Follow startup:

   ```powershell
   docker compose ps
   docker compose logs -f api-gateway farm-plot-service water-demand-service
   ```

4. Open the farmer app at <http://localhost:14200>. Register/sign in through the local Keycloak realm. All browser API traffic goes through <http://localhost:18080>.
5. Stop without deleting data:

   ```powershell
   docker compose down
   ```

The MySQL volume persists between starts. Do not use `docker compose down -v` unless you intend to permanently remove local database data.

## Local infrastructure screens

- Eureka registry: <http://localhost:18761>
- Gateway health: <http://localhost:18080/actuator/health>
- Config Server health: <http://localhost:18888/actuator/health>
- RabbitMQ management: <http://localhost:15673>
- Keycloak admin console: <http://localhost:18180>
- Service Swagger UIs: `http://localhost:18081/swagger-ui.html` through `http://localhost:18086/swagger-ui.html`. Business API calls from the Angular app still use the Gateway.
- FastAPI health: internal Compose service only; leaf screening is unavailable until a verified model and inference adapter are supplied.

## Repository map

```text
frontend/farmer-app/                 Angular farmer application
backend/platform/                    Gateway, Eureka, Config Server
backend/services/                    MS1–MS6, each separately deployable
backend/shared/event-contracts/       Versioned RabbitMQ event payloads only
config-repo/                          Native Config Server files
infrastructure/keycloak/              Local realm/client import
infrastructure/mysql/                 Six database/user initializer
ai/leaf-screening/                    Optional FastAPI integration boundary
docs/                                 Requirements, diagrams, APIs, operations, demos
docker-compose.yml                    Full local platform
```

Each service stores its own schema and Flyway history. `ownerSub` is a technical persistence field where needed for farmer-scoped access; it does not alter the approved UML business attributes.

## Build and tests

The main backend build runs inside its Docker build image. To run it directly, use JDK 21 and Maven 3.9+, then run `mvn -f backend/pom.xml test`. To build the Angular app directly, use a Node version supported by Angular 21, then run `npm install` and `npm run build` from `frontend/farmer-app`. FastAPI tests are documented in `docs/testing/test-report.md`.

The integration status and actual executed results are recorded in [the test report](docs/testing/test-report.md). No deployment or test is called successful until the corresponding command completes and is checked.

For tomorrow's walkthrough, use the [presentation guide](docs/demo/presentation-guide.md), [professor checklist](docs/demo/professor-checklist.md), [six-service API/Gateway reference](docs/architecture/api-reference.md), and [requirements traceability](docs/requirements/traceability.md).

A synthetic dataset for software demonstrations, explicitly marked as non-agronomic input, is in [demo-dataset.md](docs/demo/demo-dataset.md).

## Important limitations

- No live weather provider credentials or live weather feed are configured. Users can enter sourced observations; explicitly labelled demonstration observations are not live data.
- Crop suitability returns `UNKNOWN` until a sourced, reviewed ruleset exists.
- MS4 refuses estimates when a daily ET₀, crop Kc, plot area, or irrigation efficiency is missing or stale. Formula and assumptions are in [water-demand.md](docs/architecture/water-demand.md).
- FastAPI validates images but does not predict disease. A model and validated inference adapter are required.
- This platform provides estimates and record keeping. It does not control irrigation equipment.
