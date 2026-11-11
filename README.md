# AquaWise Tunisia

AquaWise Tunisia is an academic Spring Boot microservices project organized by a team of six students. This scaffold is for **Validation 1 (Session 4)** and records the planned structure and service boundaries.

## Repository layout

| Path | Purpose |
| --- | --- |
| `Backend/` | Spring Boot service directories |
| `Frontend/` | Frontend workspace |
| `Documentation/Presentation/` | Validation slides and supporting material |
| `Documentation/Diagrams/` | Architecture and service interaction diagrams |
| `Documentation/API-Contracts/` | Draft API and integration contracts |
| `Documentation/Technical-Document/` | Technical report and design decisions |
| `Infrastructure/` | Future environment and deployment configuration |

## Final microservice architecture

| Service | Directory under `Backend/` | Local port |
| --- | --- | --- |
| MS1 – User & Access Management (NEW) | `user-access-service/` | 8081 |
| MS2 – Farm & Field Management | `farm-field-service/` | 8082 |
| MS3 – Crop & Soil Management | `crop-soil-service/` | 8083 |
| MS4 – Weather & Climate Intelligence | `weather-climate-service/` | 8084 |
| MS5 – Smart Irrigation Planning | `smart-irrigation-service/` | 8085 |
| MS6 – Water Consumption & Analytics | `water-consumption-analytics-service/` | 8086 |

These are the team's final six service names. Detailed interfaces remain subject to the Session 4 design review.

## Verify the scaffold

From the repository root in PowerShell, run:

```powershell
tree /F /A
git status --short --untracked-files=all
```

Check for the six backend service directories, four documentation subdirectories, `Frontend/`, and `Infrastructure/`.

## Validation 1 package

AquaWise Tunisia helps farmers and farm teams plan irrigation and compare measured water use with approved schedules. The proposed architecture uses Angular, Spring Cloud Gateway, Eureka, Spring Cloud Config, Keycloak, OpenFeign, RabbitMQ, Docker Compose and Swagger/OpenAPI. MS1–MS5 plan private MySQL databases. MS6 plans MongoDB. See the [technical design](Documentation/Technical-Document/Validation-1.md), [diagrams](Documentation/Diagrams/README.md), [API contracts](Documentation/API-Contracts/README.md) and [team plan](Documentation/TEAM-PLAN.md).

Start with the [simple-English defense guide](Documentation/SESSION4_DEFENSE_GUIDE.md), the [data model](Documentation/DATA-MODEL.md), and the [final design review](Documentation/SESSION4_DESIGN_REVIEW.md).

The [defense deck](Documentation/Presentation/AquaWise-Tunisia-Validation-1.pptx) includes timed speaker notes. The [PDF report](Documentation/Technical-Document/Validation-1.pdf) is available for sharing. See [VALIDATION1_STATUS.md](VALIDATION1_STATUS.md) for the test and evaluation audit.

### Local backend setup

Use JDK 21 and Maven 3.9+. Each service is an independent Maven project and needs no database or infrastructure process for this milestone.

| Service | Local port |
| --- | --- |
| `user-access-service` | 8081 |
| `farm-field-service` | 8082 |
| `crop-soil-service` | 8083 |
| `weather-climate-service` | 8084 |
| `smart-irrigation-service` | 8085 |
| `water-consumption-analytics-service` | 8086 |

From the repository root, repeat with each directory name. Run each long-lived service in a separate terminal.

```powershell
cd Backend/user-access-service
mvn clean verify
mvn spring-boot:run
```

From another terminal, check `Invoke-RestMethod http://localhost:8081/actuator/health`. Substitute the appropriate port. The test also starts a web server on a random port and checks Actuator over HTTP.

### Local frontend setup

Use Node.js 24 and npm. From `Frontend/`, run `npm ci` and `npm start`. Open `http://localhost:4200`. Run `npm run build` to verify the production build.

Follow [CONTRIBUTING.md](CONTRIBUTING.md) and [AGENTS.md](AGENTS.md). Review the [roadmap](Documentation/Technical-Document/Validation-1.md#11-development-timeline) before starting implementation.
