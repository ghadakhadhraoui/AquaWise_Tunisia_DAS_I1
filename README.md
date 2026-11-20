# AquaWise Tunisia

AquaWise Tunisia is an academic microservices project for irrigation management in Tunisia. The current evaluation includes six independent Spring Boot Hello services, Eureka discovery and the existing Angular status page. Business features are documented as planned.

## Team

| Module | Responsibility | Student |
| --- | --- | --- |
| MS1 | Farm & Plot Management | Yesmine Fattoum |
| MS2 | Agro-Environment | Ghada Khadhraoui |
| MS3 | Crop Suitability & Seasons | Noor Al Yaqeen Babay |
| MS4 | Water Demand Estimates | Omar Hlal |
| MS5 | Seasonal Water Budget & Supply | Emna Dridi |
| MS6 | Irrigation Journal & Analytics | Firas Hassine |

Instructor: Badia Bouhdid.

## Implemented and planned

Implemented: six public Hello endpoints, Actuator health, Eureka registration and Angular ONLINE/OFFLINE status.
Business APIs, databases, ownership checks, weather and soil integration, alerts and notifications are NOT IMPLEMENTED.
Gateway, Config Server, Keycloak, RabbitMQ and Python screening are proposed architecture, not demo dependencies.

## Structure

```text
Backend/                         Six independent Spring Boot projects and tests
Frontend/                        Angular status page
Infrastructure/eureka-server/    Eureka Discovery Server
Documentation/Diagrams/          UML and architecture sources and exports
Documentation/API-Contracts/     Proposed business interfaces
Documentation/References/        Handbooks and source provenance
Documentation/Technical-Document/ Editable report and PDF
```

## Requirements

- JDK 17. Spring Boot 4.0.9 and Spring Cloud 2025.1.4 are retained.
- Internet access for the first build. The included Maven Wrapper downloads Maven 3.9.11.
- Node.js 24 and npm only if running the optional Angular status page.

## Run on Windows

Download and extract the main branch. Open CMD in the project root containing mvnw.cmd. Set Java if necessary, adapting the path to your installation:

```cmd
set "JAVA_HOME=C:\Program Files\Java\jdk-17"
set "PATH=%JAVA_HOME%\bin;%PATH%"
```

Start Eureka in one terminal, then each service in its own terminal from the same project root:

```cmd
mvnw.cmd -f Infrastructure/eureka-server/pom.xml spring-boot:run
mvnw.cmd -f Backend/farm-plot-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/agro-environment-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/crop-suitability-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/water-demand-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/water-budget-service/pom.xml spring-boot:run
mvnw.cmd -f Backend/irrigation-journal-service/pom.xml spring-boot:run
```

Open [Eureka](http://localhost:8761/) after startup and allow registration time.
The services register using their existing application names. EUREKA_SERVER_URL optionally overrides the registry address.
This registry is for an unauthenticated local demo. To run one Hello service without discovery, append
`"-Dspring-boot.run.arguments=--eureka.client.enabled=false"` to its Maven command.
Each service also exposes `/actuator/health`. localhost refers to the computer running the applications.

| Service | URL | Expected response |
| --- | --- | --- |
| MS1 | http://localhost:8081/hello | Hello from MS1 |
| MS2 | http://localhost:8082/hello | Hello from MS2 |
| MS3 | http://localhost:8083/hello | Hello from MS3 |
| MS4 | http://localhost:8084/hello | Hello from MS4 |
| MS5 | http://localhost:8085/hello | Hello from MS5 |
| MS6 | http://localhost:8086/hello | Hello from MS6 |

No database, Keycloak or Config Server is needed. Keep manually started terminals open; Ctrl+C stops a service.

Build and test with `mvnw.cmd clean verify`. Stop running jars before a clean build to avoid Windows file locks. If a port is occupied, stop its earlier instance. Use mvnw.cmd rather than mvn when Maven is not installed.

## Angular

For the existing status page, run `npm ci` then `npm start` in Frontend and open http://localhost:4200. It shows the six real Hello responses or OFFLINE through the development proxy; it has no notification interface. Use `npm run build` for a production build.

## Academic design documents

The [MS2 handbook](Documentation/References/02_MS2_Agro_Environment_Student_Handbook.md), [shared REST contracts](Documentation/API-Contracts/farm-plot-service.md#shared-proposed-rest-integration) and [architecture](Documentation/Diagrams/01-architecture.svg) describe planned functionality. Soil information is intended to come from a dataset, not farmer submission. Dataset selection, alerts and notifications remain unimplemented.

The [technical report](Documentation/Technical-Document/Validation-1.pdf), [team plan](Documentation/TEAM-PLAN.md) and [verification record](Documentation/VERIFICATION.md) provide academic context and test evidence.

- Class diagrams: existing 02 through 07 sources and SVGs in Documentation/Diagrams. Open SVGs in a browser; edit their matching Mermaid sources.
- [REST sequence](Documentation/Diagrams/08-synchronous.svg), [events](Documentation/Diagrams/09-asynchronous.svg), [farmer workflow](Documentation/Diagrams/10-farmer-workflow.svg), [global use cases](Documentation/Diagrams/15-global-use-cases.svg). The use-case source is PlantUML.
- [MS1](Documentation/API-Contracts/farm-plot-service.md), [MS2](Documentation/API-Contracts/agro-environment-service.md), [MS3](Documentation/API-Contracts/crop-suitability-service.md), [MS4](Documentation/API-Contracts/water-demand-service.md), [MS5](Documentation/API-Contracts/water-budget-service.md), [MS6](Documentation/API-Contracts/irrigation-journal-service.md) business contracts.
- [Events and shared data rules](Documentation/API-Contracts/events.md#shared-proposed-data-and-error-conventions), [optional Python contract](Documentation/API-Contracts/shared-leaf-screening.md), [unresolved design decisions](Documentation/REFERENCE-DECISIONS.md).

These diagrams are planned models, not implemented Java entities. Solid associations show multiplicities; filled diamonds indicate composition; dashed arrows show dependencies. Optional attributes are nullable. Projections are local copies; cross-service IDs are not database foreign keys.
The supplied 01-global-architecture.png differs from the adopted design; do not present it as an equivalent final diagram. The restored report contains historical assumptions. The final presentation is managed externally and absent locally.
Handbooks retain their source claims. Documentation/References/MANIFEST.json records provenance and original/amended MS2 hashes; the updated MS2 handbook supersedes manual-soil proposals. Future shared platform responsibilities remain to be agreed.
For report maintenance only, run `tectonic Validation-1.tex` from Documentation/Technical-Document, keeping architecture.png beside it. No report regeneration is needed to run the applications.
Existing application tests disable discovery so they do not require Eureka. For one service, run `mvnw.cmd -f Backend/<service-folder>/pom.xml clean verify`.
Keep manual terminals open; never stop unrelated Java processes.
