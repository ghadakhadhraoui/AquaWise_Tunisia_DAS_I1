# AquaWise Tunisia - Smart Irrigation Management

AquaWise Tunisia is an academic microservices project focused on irrigation management for Tunisian farms. The proposed platform helps farmers describe their plots, understand environmental conditions, select suitable crops, estimate water demand and compare irrigation plans with recorded use.

The current prototype demonstrates the technical foundation: **six independent Spring Boot applications, Eureka service discovery and an Angular dashboard**, with MS2 Hello routing and centralized Swagger documentation through Gateway. Each service returns its own Hello message. MS2 additionally provides a persistent local demonstration of alert rules, environmental alerts and in-app notifications. Real agricultural integrations remain planned.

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

The responsibilities above describe the intended business modules. Each module implements `GET /hello`; MS2 additionally implements fixture-based environmental retrieval and local alert-rule/notification APIs.

## Technology Stack

| Layer | Technology | Current use |
| --- | --- | --- |
| Language | Java 17 | Six microservices and the discovery server |
| Backend framework | Spring Boot 4.0.9 | Independent HTTP applications |
| Service discovery | Spring Cloud 2025.1.4 / Netflix Eureka | Registry and service registration |
| API Gateway | Spring Cloud Gateway WebFlux | MS2 Hello, environmental fixtures and OpenAPI routing on port 8080 |
| API documentation | Springdoc OpenAPI 3.0.3 | MS2 specification and centralized Swagger UI |
| Frontend | Angular 21 and TypeScript | Homepage, service status and MS2 environmental workspace |
| MS2 storage | Spring Data JPA / XAMPP MariaDB | Persistent rules, alert history and notifications; isolated H2 tests |
| Frontend tooling | Node.js 24 and npm | Dependency installation, development server and build |
| Java build | Maven Wrapper 3.9.11 | Build and test without a separate Maven installation |
| Health checks | Spring Boot Actuator | `/actuator/health` |
| Tests | JUnit, Spring Boot Test and AssertJ | Existing application health tests |

The MS2 technical demonstration uses Gateway. Start MySQL in XAMPP before MS2. Keycloak, RabbitMQ, a Config Server and Python are not required.

## Current Features

- Six separately runnable Spring Boot microservices on ports **8081-8086**.
- A public `GET /hello` endpoint in every service, returning `Hello from MS1` through `Hello from MS6`.
- Eureka Discovery Server on port **8761**, showing registered services.
- Gateway on port **8080**, routing MS2 Hello, environmental fixtures and its OpenAPI specification through Eureka discovery.
- Centralized Swagger UI on Gateway, documenting MS2 Hello and demonstration environmental retrieval.
- A read-only in-memory dataset for two synthetic plot UUIDs; unknown plots return HTTP 404 without environmental values.
- Angular status page on port **4200**, displaying the real response from each backend.
- ONLINE/OFFLINE status and a refresh action in the existing Angular page.
- Health endpoints and existing automated application health tests.

The MS2 workspace at http://localhost:4200/ms2-environment supports farm-based weather-condition CRUD, explicit weather evaluation, alert acknowledgement and notifications through Gateway, independently of MS1. The default `dev` profile connects to XAMPP MariaDB at `localhost:3306/environment_db`. Create the database once with `CREATE DATABASE IF NOT EXISTS environment_db;` in phpMyAdmin. Local defaults are username `root` and an empty password; override them with `MS2_DB_USERNAME`, `MS2_DB_PASSWORD` and optionally `MS2_DB_URL`. The original H2 file at `${user.home}/.aquawise/ms2/environment_db.mv.db` is preserved; its records are not automatically migrated. Rules, alerts and notifications survive restarts. Tests use a separate in-memory H2 database.

This is a public, local demonstration for two temporary farm references (Olive Grove in Kairouan and Green Valley in Béja), mapped to the preserved plot fixtures. Farm names and coordinates are illustrative, not registered real farms. Authentication, MS1 ownership checks, real weather/soil providers and production database deployment are **not integrated**. Do not use private plot data. Snapshot temperature, daily maximum temperature, daily rainfall, wind, humidity and ET0 have separate labelled demonstration values. Monthly rainfall is display-only, not daily rainfall.

A successful Hello response proves that the application is running and serving HTTP requests. It does not demonstrate a business API, database operation or inter-service business workflow.

## Planned Business Features

**The full business workflows below remain proposed.** MS2 supports synthetic environmental retrieval and persistent farm weather conditions, alerts and notifications. Existing plot-based ET0/soil-pH APIs are retained for compatibility. Weather, climate and soil response records remain in-memory; only alert rules, alerts and notifications are JPA entities. The earlier temperature/rainfall calculator remains preserved and unit-tested, without real-provider integration.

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

Soil values are intended to come from a dataset, **not manual farmer submission**. No dataset has been selected or integrated. Farm weather-condition CRUD, temperature/daily-rain/wind/humidity/ET0 evaluation, XAMPP database persistence and Angular notifications are implemented with synthetic fixtures. Real-provider forecasts, prolonged dry-weather integration and MS1 ownership remain planned.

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

Gateway implements MS2 Hello, environmental retrieval, alert/notification operations and OpenAPI routing. Other modules' Gateway routes and business APIs remain planned. Authentication, real providers, production database deployment, messaging and Python screening are not integrated. The earlier forecast calculator is preserved; runtime farm conditions reuse its comparisons and temperature validation with labelled demonstration observations.

## Setup

### 1. Install Prerequisites

- A full **JDK 17** installation.
- **Node.js 24 and npm** to run Angular.
- Internet access for the first Maven and npm dependency downloads.
- Git if cloning; downloading and extracting the ZIP is also sufficient.

The Maven Wrapper is included. You do not need to install Maven separately.

### 2. Download the Repository

```cmd
git clone --branch ms2-envi-and-alerts https://github.com/ghadakhadhraoui/AquaWise_Tunisia_DAS_I1.git
cd AquaWise_Tunisia_DAS_I1
```

Alternatively, download the intended branch ZIP and extract it. The complete MS2 demonstration is on `ms2-envi-and-alerts`. Select this branch when downloading the ZIP; `main` contains the frontend template but not the complete MS2 backend. Open the extracted project folder in VS Code.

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

The root build includes the six services and Eureka. Gateway is built separately with `mvnw.cmd -f Infrastructure/gateway/pom.xml clean verify`. Existing service tests check health on random ports with discovery disabled, so Eureka does not have to be running for those tests.

Stop running application JARs before a clean build to avoid Windows file locks.

## Running the Applications

Use a separate terminal for each application. Keep every terminal open while demonstrating the project. For the independent MS2 demonstration, only Eureka, agro-environment-service, Gateway and Angular are required; the other five microservices can remain stopped.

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

### 3. Start Gateway for MS2

From the project root, in another terminal:

```cmd
mvnw.cmd -f Infrastructure/gateway/pom.xml spring-boot:run
```

For the individual MS2 evaluation, only Eureka, MS2, Gateway and Angular need to run. Gateway resolves MS2 by its Eureka name, rewrites `/api/ms2/hello` to `/hello`, and forwards the response. Other modules have no Gateway routes yet.
Open [centralized Swagger UI](http://localhost:8080/swagger-ui.html), select **MS2 - Agro-Environment**, expand **GET /hello**, click **Try it out**, then **Execute**. The Request URL must be `http://localhost:8080/api/ms2/hello` and the response must be `Hello from MS2`.
MS2's direct specification is [localhost:8082/v3/api-docs](http://localhost:8082/v3/api-docs); its Gateway-served specification is [localhost:8080/api/ms2/v3/api-docs](http://localhost:8080/api/ms2/v3/api-docs).
Gateway must own port 8080. Report a port conflict rather than stopping an unrelated process.

### 4. Start Angular

In another terminal, from the project root:

```cmd
cd Frontend
npm ci
npm start
```

Open **http://localhost:4200/**. The development proxy sends MS2 requests through Gateway; the other five entries retain their direct backend targets. The homepage opens the farm environment workspace, with demonstration weather, persistent condition CRUD, alerts and notifications. Technical connectivity checks remain available in the workspace. Python screening is not implemented.

### 5. Stop the Applications

Press **Ctrl+C** in each application terminal, including Angular, Gateway and Eureka. Stop only the processes associated with this project.

## MS2 Demonstration Environment Endpoint

`GET /api/v1/environment/plots/{id}` returns `plotId`, `demoData: true`, a synthetic-data notice, and `weatherSnapshot`, `climateSummary` and `soilObservation` together. Every component retains the plot UUID and source. Weather has `fetchedAt`; climate and soil have `sourceTimestamp`.

| Fixture UUID | Direct MS2 | Through Gateway |
| --- | --- | --- |
| `11111111-1111-4111-8111-111111111111` | [Plot 1](http://localhost:8082/api/v1/environment/plots/11111111-1111-4111-8111-111111111111) | [Plot 1 through Gateway](http://localhost:8080/api/v1/environment/plots/11111111-1111-4111-8111-111111111111) |
| `22222222-2222-4222-8222-222222222222` | [Plot 2](http://localhost:8082/api/v1/environment/plots/22222222-2222-4222-8222-222222222222) | [Plot 2 through Gateway](http://localhost:8080/api/v1/environment/plots/22222222-2222-4222-8222-222222222222) |

These identifiers, values, sources and fixed timestamps are artificial fixtures, not verified MS1 plots, actual measurements, live forecasts or an integrated soil dataset. ET0 and rainfall are in millimeters; pH is unitless. Unknown valid UUIDs return HTTP 404 with no environmental components; malformed UUIDs return HTTP 400.
This public fixture endpoint must not serve private real-plot data until authentication and MS1 ownership verification are implemented. No Angular environment interface has been added.
In [centralized Swagger](http://localhost:8080/swagger-ui.html), expand the environment GET, click Try it out, enter either UUID and Execute. Its Request URL must start with `http://localhost:8080/api/v1/environment/plots/`.

## Main URLs

| Application | Port | URL | Expected result |
| --- | --- | --- | --- |
| MS1 - Farm & Plot | 8081 | http://localhost:8081/hello | Hello from MS1 |
| MS2 - Agro-Environment | 8082 | http://localhost:8082/hello | Hello from MS2 |
| MS3 - Crop Suitability | 8083 | http://localhost:8083/hello | Hello from MS3 |
| MS4 - Water Demand | 8084 | http://localhost:8084/hello | Hello from MS4 |
| MS5 - Water Budget | 8085 | http://localhost:8085/hello | Hello from MS5 |
| MS6 - Irrigation Journal | 8086 | http://localhost:8086/hello | Hello from MS6 |
| MS2 via Gateway | 8080 | http://localhost:8080/api/ms2/hello | Hello from MS2 |
| Centralized Swagger UI | 8080 | http://localhost:8080/swagger-ui.html | Select MS2 and execute its Hello API |
| MS2 OpenAPI via Gateway | 8080 | http://localhost:8080/api/ms2/v3/api-docs | Generated OpenAPI JSON |
| Eureka | 8761 | http://localhost:8761/ | Registered applications |
| Angular | 4200 | http://localhost:4200/ | Service status page |

Every backend also exposes `/actuator/health` on its own port, for example http://localhost:8081/actuator/health.

`localhost` refers to the computer running the applications. Downloading the repository does not start the servers automatically.

## Architecture

The current demonstration has four parts:

- **Spring Boot services:** independent projects, each with an application class, controller, configuration and test.
- **Eureka:** maintains the registry of running services. It does not implement the agricultural workflows or proxy the Angular requests.
- **Gateway:** discovers MS2 through Eureka, routes its Hello, environmental fixture and specification requests and hosts centralized Swagger UI.
- **Angular:** displays Hello responses through its development proxy; the MS2 path goes through Gateway.

MS2 uses plain Java records and an immutable map for the two demonstration plots. Rules, alerts and notifications use JPA repositories; live environmental integrations and authenticated business workflows remain planned.

Springdoc generates the MS2 specification from its implemented controller. Gateway serves that specification under `/api/ms2/v3/api-docs`; forwarded headers keep Swagger Hello execution on port 8080 with the `/api/ms2` prefix. The environment operation overrides its Swagger server to `/`, preserving the canonical `/api/v1/environment/plots/{id}` path through Gateway. Teammates can later add a documentation route and another named Swagger URL without changing the UI code.

The design documents describe future business boundaries, REST calls and asynchronous events. These proposed interactions should be explained separately from the running prototype.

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
    gateway/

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

Each Spring Boot service retains its own `pom.xml`, `src/main/java`, `src/main/resources` and `src/test/java`. The root `pom.xml` groups the six services and Eureka for building and testing. Gateway is an additional independent Maven project and uses the same root Maven Wrapper.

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

For the MS2 demonstration, open http://localhost:4200/ms2-environment:

1. Select **Olive Grove — Demo** in Kairouan.
2. Open **Weather conditions**, choose **Add condition**, and save a snapshot-temperature condition **greater than 35 °C**.
3. Saving automatically checks the weather. Its simulated snapshot temperature is 36.5 °C, so MS2 creates an alert and notification. **Evaluate Weather** can recheck it manually.
4. Evaluate again: the same active condition creates no duplicate notification. Open Notifications and mark it read.
5. Edit, disable or delete the condition; alert history and notifications remain. Switch farms to verify independent conditions.

Weather retrieval is read-only. Angular automatically calls the separate evaluation POST after saving or enabling a condition; Evaluate Weather also allows a manual recheck. There is no background forecast service. Conditions are managed within MS2 until MS1 provides its farm creation UI and compatible API. No running MS1 is required.

Temporary farm references (their names, locations and coordinates come from MS2, not Angular):

| Farm | Stable demonstration UUID | Coordinates |
| --- | --- | --- |
| Olive Grove — Demo, Kairouan | `aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1` | 35.6781 N, 10.0963 E |
| Green Valley — Demo, Béja | `aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2` | 36.7333 N, 9.1833 E |

DemoFarmService is a temporary lookup, not an MS1 Farm entity or database. Weather conditions, generated alerts and notifications are real JPA records in the persistent XAMPP MariaDB database. The separate lookup can later be replaced with an MS1 call. Farm IDs and the existing plot IDs are distinct.

Verified locally: **22 MS2 tests passed**, Angular production build passed (one existing CSS-size warning), Angular and Swagger CRUD passed through Gateway, and persistent conditions/notifications survived an MS2 restart.

The centralized [Swagger UI](http://localhost:8080/swagger-ui.html) exposes the implemented APIs. Business operations use the root server `/`, so Try it out executes on Gateway 8080, while Hello retains `/api/ms2/hello`. Real providers, private ownership and future module workflows are not verified by this demonstration.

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
