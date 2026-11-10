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

## Planned backend services

| Directory under `Backend/` | Planned responsibility |
| --- | --- |
| `common-user-service/` | User profiles, farm memberships and worker assignments |
| `ms1-farm-service/` | Farms and plots |
| `ms2-crop-soil-service/` | Crop and soil information |
| `ms3-weather-service/` | Weather information |
| `ms4-irrigation-service/` | Irrigation estimates, schedules and task completion |
| `ms5-analytics-service/` | Consumption records, analytics and cost reporting |

The service boundaries are working assumptions for the team to review during Validation 1.

## Verify the scaffold

From the repository root in PowerShell, run:

```powershell
tree /F /A
git status --short --untracked-files=all
```

Check for the six backend service directories, four documentation subdirectories, `Frontend/`, and `Infrastructure/`.

## Validation 1 package

AquaWise Tunisia helps farmers and farm teams plan irrigation and compare measured water use with approved schedules. The proposed architecture uses Angular, Spring Cloud Gateway, Eureka, Spring Cloud Config, Keycloak, OpenFeign, RabbitMQ, Docker Compose and Swagger/OpenAPI. Common and MS1–MS4 plan private MySQL databases. MS5 plans MongoDB. See the [technical design](Documentation/Technical-Document/Validation-1.md), [diagrams](Documentation/Diagrams/README.md), [API contracts](Documentation/API-Contracts/README.md) and [team plan](Documentation/TEAM-PLAN.md).

The [defense deck](Documentation/Presentation/AquaWise-Tunisia-Validation-1.pptx) includes timed speaker notes. The [PDF report](Documentation/Technical-Document/Validation-1.pdf) is available for sharing. See [VALIDATION1_STATUS.md](VALIDATION1_STATUS.md) for the test and evaluation audit.

### Local backend setup

Use JDK 21 and Maven 3.9+. Each service is an independent Maven project and needs no database or infrastructure process for this milestone.

| Service | Local port |
| --- | --- |
| `common-user-service` | 8081 |
| `ms1-farm-service` | 8082 |
| `ms2-crop-soil-service` | 8083 |
| `ms3-weather-service` | 8084 |
| `ms4-irrigation-service` | 8085 |
| `ms5-analytics-service` | 8086 |

From the repository root, repeat with each directory name. Run each long-lived service in a separate terminal.

```powershell
cd Backend/common-user-service
mvn clean verify
mvn spring-boot:run
```

From another terminal, check `Invoke-RestMethod http://localhost:8081/actuator/health`. Substitute the appropriate port. The test also starts a web server on a random port and checks Actuator over HTTP.

### Local frontend setup

Use Node.js 24 and npm. From `Frontend/`, run `npm ci` and `npm start`. Open `http://localhost:4200`. Run `npm run build` to verify the production build.

Follow [CONTRIBUTING.md](CONTRIBUTING.md) and [AGENTS.md](AGENTS.md). Review the [roadmap](Documentation/Technical-Document/Validation-1.md#11-development-timeline) before starting implementation.
