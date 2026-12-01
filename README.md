# AquaWise Tunisia - Smart Irrigation Management

AquaWise Tunisia is an academic microservices project focused on irrigation management for Tunisian farms. The proposed platform helps farmers describe their plots, understand environmental conditions, select suitable crops, estimate water demand and compare irrigation plans with recorded use.

The current prototype demonstrates the technical foundation: **six independent Spring Boot applications, Eureka service discovery and an Angular dashboard**. Each service returns its own Hello message. The agricultural workflows remain design work for later implementation.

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

The responsibilities above describe the intended business modules. The implemented endpoint in each module is currently `GET /hello`.

## Technology Stack

| Layer | Technology | Current use |
| --- | --- | --- |
| Language | Java 17 | Six microservices and the discovery server |
| Backend framework | Spring Boot 4.0.9 | Independent HTTP applications |
| Service discovery | Spring Cloud 2025.1.4 / Netflix Eureka | Registry and service registration |
| Frontend | Angular 21 and TypeScript | Hello responses and service status |
| Frontend tooling | Node.js 24 and npm | Dependency installation, development server and build |
| Java build | Maven Wrapper 3.9.11 | Build and test without a separate Maven installation |
| Health checks | Spring Boot Actuator | `/actuator/health` |
| Tests | JUnit, Spring Boot Test and AssertJ | Existing application health tests |

The current demonstration does not require MySQL, Keycloak, RabbitMQ, an API Gateway, a Config Server or Python.

## Current Features

- Six separately runnable Spring Boot microservices on ports **8081-8086**.
- A public `GET /hello` endpoint in every service, returning `Hello from MS1` through `Hello from MS6`.
- Eureka Discovery Server on port **8761**, showing registered services.
- Angular status page on port **4200**, displaying the real response from each backend.
- ONLINE/OFFLINE status and a refresh action in the existing Angular page.
- Health endpoints and existing automated application health tests.

A successful Hello response proves that the application is running and serving HTTP requests. It does not demonstrate a business API, database operation or inter-service business workflow.

## Planned Business Features

**Everything in this section is proposed and NOT IMPLEMENTED.** The classes shown in UML diagrams are design models, not existing Java entities or database tables.

### MS1 - Farm & Plot Management

- Register farms and their plots.
- Store plot area, coordinates and irrigation settings.
- Associate each farm and plot with its owner.
- Provide ownership and location information to other services.

### MS2 - Agro-Environment

- Retrieve weather forecasts and historical climate information.
- Obtain soil information from a selected dataset using plot coordinates.
- Retain data sources, timestamps, missing values and uncertainty.
- Let farmers define high-temperature, heavy-rainfall and prolonged forecast dry-weather alert rules.
- Evaluate forecasts against these rules and expose private environmental notifications.

Soil values are intended to come from a dataset, **not manual farmer submission**. No dataset has been selected or integrated. The planned alert rules, evaluation process, persistence and Angular notification controls are not implemented.

### MS3 - Crop Suitability & Seasons

- Maintain crop reference information.
- Compare candidate crops with available environmental context.
- Explain suitability checks and show UNKNOWN when required information is missing.
- Record the farmer's planting selection.

### MS4 - Water Demand Estimates

- Estimate daily and weekly reference crop-water demand.
- Use explicit units, crop references and environmental inputs.
- Provide seasonal estimates based on historical climate scenarios.
- Keep the calculation method and input provenance identifiable.

### MS5 - Seasonal Water Budget & Supply

- Record declared water sources and expected deliveries.
- Compare available supply with seasonal demand scenarios.
- Support storage readings where applicable.
- Use MS4 estimates rather than duplicate water-demand calculations.

### MS6 - Irrigation Journal & Analytics

- Record declared irrigation events.
- Compare recorded quantities with planned quantities.
- Highlight differences with available context.
- Optionally request leaf-image screening from a future Python component, subject to scope confirmation.

Gateway routing, authentication, business databases, messaging and Python screening appear in the proposed architecture only. They are not needed for the current Hello evaluation.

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

The root build includes the six services and Eureka. Existing service tests check health on random ports with discovery disabled, so Eureka does not have to be running for those tests.

Stop running application JARs before a clean build to avoid Windows file locks.

## Running the Applications

Use a separate terminal for each application. Keep every terminal open while demonstrating the project.

### 1. Start Eureka

From the project root:

```cmd
mvnw.cmd -f Infrastructure/eureka-server/pom.xml spring-boot:run
```

Open **http://localhost:8761/**. This is the service registry; it lists services that register with it.

### 2. Start the Six Microservices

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

Open **http://localhost:4200/**. The development proxy forwards requests to the six backend services. The page displays their real Hello responses or OFFLINE when a service is unavailable. It does not display business notifications or screening results.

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

The current demonstration has three parts:

- **Spring Boot services:** independent projects, each with an application class, controller, configuration and test.
- **Eureka:** maintains the registry of running services. It does not implement the agricultural workflows or proxy the Angular requests.
- **Angular:** requests the six Hello endpoints through its development proxy and displays their responses.

There are no implemented business entities, repositories, database migrations or authenticated business workflows in the current submission.

The design documents describe future service boundaries, REST calls and asynchronous events. These proposed interactions should be explained separately from the running prototype.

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

  Infrastructure/
    eureka-server/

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

Each Spring Boot service retains its own `pom.xml`, `src/main/java`, `src/main/resources` and `src/test/java`. The root `pom.xml` groups the seven Java projects for building and testing.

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
| Planned optional Python contract | [shared-leaf-screening.md](Documentation/API-Contracts/shared-leaf-screening.md) |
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

To demonstrate the prototype, start the applications, open the six Hello URLs, check the six Eureka registrations and refresh the Angular status page. These checks do not verify the planned business APIs.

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
- Do not claim measured water savings, real soil measurements or completed alerts from the Hello demonstration.
- Obtain explicit approval before committing or pushing changes.

## Technical Documentation

The following documents describe our proposed AquaWise architecture, microservices, and system design.

- [Technical Specification (Draft)](Documentation/Technical-Document/AquaWise_Technical_Specification_v1.2.pdf)
- [UML Diagrams (PDF)](Documentation/Technical-Document/AquaWise_UML_Diagrams_v1.2.pdf)
- [Individual Use Case Diagrams](Documentation/Diagrams/)
- [AquaWise Explainer Video](Documentation/Presentation/AquaWise_explainer_silent.mp4)

**Note:** The technical documents describe the planned system. The implemented functionality is tracked separately in the project code and API documentation.
