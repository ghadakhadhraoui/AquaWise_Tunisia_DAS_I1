# AquaWise Tunisia - Smart Irrigation Management

AquaWise Tunisia is an academic microservices project focused on irrigation management for Tunisian farms. The proposed platform helps farmers describe their plots, understand environmental conditions, select suitable crops, estimate water demand and compare irrigation plans with recorded use.

The project runs **six independent Spring Boot services** behind an API Gateway, with Keycloak login, one MySQL database per service, RabbitMQ events, a Config Server, Eureka discovery, a small Python service and an Angular site.

## Team

| Module | Developer | Responsibility |
| --- | --- | --- |
| MS1 - Farm & Plot Management | Yesmine Fattoum | Farms, plots, coordinates and irrigation setup |
| MS2 - Agro-Environment | Ghada Khadhraoui | Weather, historical climate, dataset-based soil context and environmental alerts |
| MS3 - Crop Suitability & Seasons | Noor Al Yaqeen Babay | Crop suitability, crop references and planting selections |
| MS4 - Water Demand Estimates | Omar Hlal | Daily, weekly and seasonal crop-water-demand estimates |
| MS5 - Seasonal Water Budget & Supply | Emna Dridi | Water sources, deliveries and seasonal supply scenarios |
| MS6 - Irrigation Journal & Analytics | Firas Hassine | Irrigation records and comparisons with planned water use |

**Professor:** Badia Bouhdid (Badi3a).

## Technology Stack

| Layer | Technology | Current use |
| --- | --- | --- |
| Language | Java 17 | Services, Gateway, Config Server and Eureka |
| Backend framework | Spring Boot 4.0.9 | Independent HTTP applications |
| Service discovery | Spring Cloud 2025.1.4 / Netflix Eureka | Registry and service registration |
| Shared settings | Spring Cloud Config | Read by the six services in Docker |
| Entry point | Spring Cloud Gateway | Routes, token check and farmer role |
| Login | Keycloak 26 | Every farmer sees only his own data |
| Calls between services | OpenFeign | Synchronous questions, with the farmer's token |
| Events | RabbitMQ 4 | Plans of MS4 and records of MS6 |
| Databases | MySQL 8 | One database per service |
| Leaf photos | Python 3 / FastAPI | Colour screening and opt-in MobileNetV2 laboratory demonstration |
| Frontend | Angular 21 and TypeScript | Farmer pages and service status |
| Frontend tooling | Node.js 24 and npm | Dependency installation, development server and build |
| Java build | Maven Wrapper 3.9.11 | Build and test without a separate Maven installation |
| Health checks | Spring Boot Actuator | `/actuator/health` |
| Tests | JUnit, Spring Boot Test and AssertJ | Business rules, HTTP and events |

## Run Everything with Docker

Docker Desktop is enough: no Java, Node or MySQL installation is needed.

```cmd
docker compose -f Backend/docker-compose.yml up --build -d --wait --wait-timeout 600
```

For a fresh build on Windows, run these commands from the repository root in PowerShell. The first command rebuilds the application images. The second replaces the containers while keeping the MySQL, Keycloak and RabbitMQ volumes. The check reports any unhealthy service, extra Compose file or mounted Java application.

```powershell
docker compose -f Backend/docker-compose.yml build --no-cache
docker compose -f Backend/docker-compose.yml up -d --no-build --force-recreate --wait --wait-timeout 600
./scripts/Test-DockerStack.ps1
```

Open **http://localhost:4200/**. The demo accounts are in `Documentation/aquawise-realm.json`.

| Address | What it is |
| --- | --- |
| http://localhost:4200 | Site |
| http://localhost:18080/ms1/swagger-ui/index.html | Swagger of MS1 through the Gateway (same path for ms2 to ms6) |
| http://localhost:8761 | Eureka |
| http://localhost:15672 | RabbitMQ |

## Final validation

See the [presentation and repeatable tests](Documentation/Integration/Final-validation.md). My Farm uses Leaflet with OpenStreetMap tiles. Click a point to fill the coordinates or use the optional location button. Manual coordinates work offline. The map marks points and does not measure parcel boundaries.

## What Works

| Module | Rules |
| --- | --- |
| MS1 | Farms and plots of one owner, irrigation efficiency, archived plots, access check for the other services |
| MS2 | Open-Meteo forecast and weather now, low / typical / high month from ten past years, soil pH and texture from SoilGrids, weather conditions, forecast alerts, notifications |
| MS3 | Crop catalogue, three explained checks (planting window, season temperature, soil pH), one active planting per plot, daily Kc |
| MS4 | Daily plan, 7-day plan with revisions, season scenarios for MS5, events sent again when RabbitMQ was stopped |
| MS5 | Water sources, deliveries and lateness, basin readings, how long the basin lasts, season scenarios |
| MS6 | Irrigation journal, comparison with the plan, the farmer's note and the weather as context, leaf photos |

The page **Season & Supply** of the site follows one plot through MS1, MS3, MS4 and MS5.

### Calls

| From | To | Why |
| --- | --- | --- |
| MS2, MS3, MS4, MS5, MS6 | MS1 | Does this land belong to the farmer? |
| MS3 | MS2 | Past temperatures of the season |
| MS4 | MS3, MS2 | Daily Kc, ET0 and climate |
| MS5 | MS4 | Season scenarios |
| MS6 | MS2, Python | Weather of a past day, leaf photo |
| MS4 → RabbitMQ | MS5, MS6 | `water.plan.created`, `water.plan.revised` |
| MS6 → RabbitMQ | MS5 | `irrigation.recorded`, `irrigation.deleted` |

### Known Limits

- Soil pH and texture are estimates of a 250 m map (SoilGrids 2.0, ISRIC, CC BY 4.0), not measurements. Without the map server, or farther than 5 km from mapped soil, they are `UNKNOWN`.
- Standard mode measures colour. The opt-in lab model answered 27 of 86 images with 15 correct, 12 wrong and 59 abstentions. See [screening evaluation](Backend/leaf-screening/RESULTS.md).
- Forecast rain is shown, not subtracted from the water plan.
- The farmer pages use the Gateway. New accounts start without farms.
- Tomato, bell pepper, carrot, celery and lettuce use [FAO-56 chapter 6](https://www.fao.org/4/x0490e/x0490e0b.htm), Tables 11 and 12, as stage and Kc references. Local ecology limits remain unknown where sources are missing.

## Setup

### 1. Install Prerequisites

- A full **JDK 17** installation.
- **Node.js 24 and npm** to run Angular.
- Internet access for the first Maven and npm dependency downloads.
- Git if cloning; downloading and extracting the ZIP is also sufficient.

The Maven Wrapper is included. You do not need to install Maven separately.

### 2. Download the Repository

```cmd
git clone https://github.com/ghadakhadhraoui/AquaWise_Tunisia_DAS_I1.git
cd AquaWise_Tunisia_DAS_I1
```

Alternatively, download the main branch ZIP and extract it. Open the extracted project folder in VS Code.

Run the Java commands below from the **project root**, where `mvnw.cmd` and `pom.xml` are located. The folder name may differ if you renamed the download.

### 3. Check Java

In Windows CMD:

```cmd
java -version
mvnw.cmd --version
```

If Java is missing or the wrong installation is selected, adapt this path to your JDK 17 installation:

```cmd
set "JAVA_HOME=C:\Program Files\Java\jdk-17"
set "PATH=%JAVA_HOME%\bin;%PATH%"
mvnw.cmd --version
```

These `set` commands apply to the current CMD window. Repeat them in new terminals if Java is not configured globally. In PowerShell, invoke the wrapper as `.\mvnw.cmd`.

### 4. Build and Run Existing Tests

```cmd
mvnw.cmd clean verify
```

The root build includes the six services, the Gateway, Eureka and the Config Server. The tests use an in-memory database and need no running service.

Stop running application JARs before a clean build to avoid Windows file locks.

## Running the Applications

Use a separate terminal for each application. Keep every terminal open while demonstrating the project.

### 1. Start Eureka

From the project root:

```cmd
mvnw.cmd -f Backend/eureka-server/pom.xml spring-boot:run
```

Open **http://localhost:8761/**. This is the service registry; it lists services that register with it.

### 2. Start the Six Microservices

Each service needs its MySQL database, and the full workflow also needs Keycloak and RabbitMQ. For the whole project, prefer Docker.

Run **one command per terminal**, all from the project root:

```cmd
mvnw.cmd -f Backend/farm-plot-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/agro-environment-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/crop-suitability-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/water-demand-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/water-budget-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/irrigation-journal-service/pom.xml spring-boot:run
```

Wait for each application to finish starting. Refresh Eureka after registration has had time to complete; all six services should appear as UP.

Each service uses its own port and can serve `/hello` directly without Angular. To run a service without discovery, append the following option to its Maven command:

```cmd
"-Dspring-boot.run.arguments=--eureka.client.enabled=false"
```

The optional `EUREKA_SERVER_URL` environment variable overrides the registry address. The default registry is `http://localhost:8761/eureka/` and is intended for a local, unauthenticated demonstration.

### 3. Start Angular

In another terminal, from the project root:

```cmd
cd Frontend
npm ci
npm start
```

Open **http://localhost:4200/**. The development proxy forwards requests to the six backend services.

### 4. Stop the Applications

Press **Ctrl+C** in each application terminal, including Angular and Eureka. Stop only the processes associated with this project.

## Main URLs

| Application | Port | URL | Expected result |
| --- | --- | --- | --- |
| MS1 - Farm & Plot | 8081 | http://localhost:8081/hello | Hello from MS1 |
| MS2 - Agro-Environment | 8082 | http://localhost:8082/hello | Hello from MS2 |
| MS3 - Crop Suitability | 8083 | http://localhost:8083/hello | Hello from MS3 |
| MS4 - Water Demand | 8084 | http://localhost:8084/hello | Hello from MS4 |
| MS5 - Water Budget | 8085 | http://localhost:8085/hello | Hello from MS5 |
| MS6 - Irrigation Journal | 8086 | http://localhost:8086/hello | Hello from MS6 |
| Eureka | 8761 | http://localhost:8761/ | Registered applications |
| Angular | 4200 | http://localhost:4200/ | Service status page |

Every backend also exposes `/actuator/health` on its own port, for example http://localhost:8081/actuator/health.

`localhost` refers to the computer running the applications. Downloading the repository does not start the servers automatically.

## Architecture

The Angular site only talks to the Gateway. The Gateway finds the services in Eureka and refuses requests without a farmer token. The addresses under `/internal` are for the services only.

## Project Structure

```text
AquaWise_Tunisia/
  Backend/
    farm-plot-service/
    agro-environment-service/
    crop-suitability-service/
    water-demand-service/
    water-budget-service/
    irrigation-journal-service/
    api-gateway/
    eureka-server/
    config-server/
    leaf-screening/
    docker-compose.yml

  Frontend/
    src/
    angular.json
    proxy.conf.json
    package.json
    package-lock.json

  Documentation/
    API-Contracts/
    Diagrams/
    References/
    Presentation/
    Technical-Document/
    TEAM-PLAN.md

  .mvn/wrapper/maven-wrapper.properties
  mvnw
  mvnw.cmd
  pom.xml
  README.md
```

Each Spring Boot service retains its own `pom.xml`, `src/main/java`, `src/main/resources` and `src/test/java`. The root `pom.xml` groups the nine Java projects for building and testing.

## Academic Documentation

| Material | Location |
| --- | --- |
| Six class diagrams | SVG files numbered 02 through 07 in `Documentation/Diagrams/` |
| REST communication sequence | [08-synchronous.svg](Documentation/Diagrams/08-synchronous.svg) |
| Proposed RabbitMQ communication | [09-asynchronous.svg](Documentation/Diagrams/09-asynchronous.svg) |
| Farmer workflow | [10-farmer-workflow.svg](Documentation/Diagrams/10-farmer-workflow.svg) |
| Global UML use cases | [15-global-use-cases.svg](Documentation/Diagrams/15-global-use-cases.svg) |
| MS1 API and shared REST rules | [farm-plot-service.md](Documentation/API-Contracts/farm-plot-service.md) |
| MS2 API | [agro-environment-service.md](Documentation/API-Contracts/agro-environment-service.md) |
| MS3 API | [crop-suitability-service.md](Documentation/API-Contracts/crop-suitability-service.md) |
| MS4 API | [water-demand-service.md](Documentation/API-Contracts/water-demand-service.md) |
| MS5 API | [water-budget-service.md](Documentation/API-Contracts/water-budget-service.md) |
| MS6 API | [irrigation-journal-service.md](Documentation/API-Contracts/irrigation-journal-service.md) |
| Event and shared data conventions | [events.md](Documentation/API-Contracts/events.md) |
| Python leaf service contract | [shared-leaf-screening.md](Documentation/API-Contracts/shared-leaf-screening.md) |
| Updated MS2 handbook | [02_MS2_Agro_Environment_Student_Handbook.md](Documentation/References/02_MS2_Agro_Environment_Student_Handbook.md) |
| Team allocation | [TEAM-PLAN.md](Documentation/TEAM-PLAN.md) |

The original architecture proposal and supplied global PNG retain older assumptions. For MS2, the updated handbook specifies dataset-based soil information and planned environmental alerts and notifications. A diagram or contract does not establish that its functionality is implemented.

`Documentation/References/MANIFEST.json` records source provenance and the original/amended MS2 handbook hashes. The final presentation is managed externally; the local Presentation folder currently contains only a placeholder. The previous report files have been removed from this checkout.

## Quality Checks

Build all Java projects and run the existing tests from the root:

```cmd
mvnw.cmd clean verify
```

Build and test one service, for example MS2:

```cmd
mvnw.cmd -f Backend/agro-environment-service/pom.xml clean verify
```

Check the Angular production build from `Frontend`:

```cmd
npm run build
```

## Common Issues

| Issue | What to check |
| --- | --- |
| `mvn` is not recognized | Use `mvnw.cmd` from the project root; no separate Maven installation is necessary |
| Java cannot compile the project | Check JDK 17 and `JAVA_HOME` with `mvnw.cmd --version` |
| POM file does not exist | Change to the project root before running commands with `-f Backend/...` |
| Port already in use | Stop the previous instance with Ctrl+C before restarting |
| Angular displays OFFLINE | Open that service's direct Hello URL and check its terminal |
| Angular reports `ECONNREFUSED` | The corresponding backend is not accepting connections on its configured port |
| Eureka does not list a service immediately | Wait for startup and registration, then refresh; check that discovery was not disabled |
| Windows cannot delete a JAR during `clean` | Stop the application using that JAR before rebuilding |
| VS Code's Oracle Java extension requests Java 21 | That extension's language-server requirement is separate from the application's Java 17 target |

## Contributor Notes

- Keep each service's changes within its agreed module scope and coordinate shared contracts with the team.
- Preserve teammates' work and existing branches.
- Keep credentials, dependency folders and generated build output out of Git.
- Label planned interfaces, sample data and missing integrations honestly.
- Do not claim measured water savings or real soil measurements.
- Obtain explicit approval before committing or pushing changes.

## Technical Documentation

The following documents describe our proposed AquaWise architecture, microservices, and system design.

- [Technical Specification (Draft)](Documentation/Technical-Document/AquaWise_Technical_Specification_v1.2.pdf)
- [UML Diagrams (PDF)](Documentation/Technical-Document/AquaWise_UML_Diagrams_v1.2.pdf)
- [Individual Use Case Diagrams](Documentation/Diagrams/)
- [AquaWise Explainer Video](Documentation/Presentation/AquaWise_explainer_silent.mp4)

**Note:** The technical documents describe the planned system. The implemented functionality is tracked separately in the project code and API documentation.
