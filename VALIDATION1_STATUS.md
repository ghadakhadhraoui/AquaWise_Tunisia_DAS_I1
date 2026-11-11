# Validation 1 status

The latest documentation-only model audit is [SESSION4_DESIGN_REVIEW.md](Documentation/SESSION4_DESIGN_REVIEW.md). It supersedes the earlier brief model names and planned wire-field descriptions below.

AquaWise Tunisia · ESPRIT · Session 4

## DONE AND VERIFIED

The existing checkout had the original scaffold on a clean `main` at `7a6897c`. The package uses the dedicated `project_presentation` branch. The private GitHub remote is `https://github.com/ghadakhadhraoui/AquaWise_Tunisia_DAS_I1.git`.

### Backend evidence

Used workspace-local JDK 21.0.8 and Maven 3.9.11. The system Java was 17 and the checkout had no Maven Wrapper. Each POM pins Spring Boot 4.0.9 and Java 21. Ran `mvn clean verify` independently in every service, then ran the six packaged JARs together and checked their configured health URLs.

| Service | Port | Compile and package | Startup HTTP test | Packaged JAR health |
| --- | ---: | --- | --- | --- |
| MS1 User & Access | 8081 | PASS | 1 passed | UP |
| MS2 Farm | 8082 | PASS | 1 passed | UP |
| MS3 Crop & Soil | 8083 | PASS | 1 passed | UP |
| MS4 Weather | 8084 | PASS | 1 passed | UP |
| MS5 Irrigation | 8085 | PASS | 1 passed | UP |
| MS6 Analytics | 8086 | PASS | 1 passed | UP |

No failures, errors or skipped backend tests. All six health checks returned `UP` with external infrastructure stopped or absent. The startup tests use random ports and perform a real HTTP request. Packaged JARs were stopped after verification.

### Frontend and deliverables

- Angular 21 built successfully using Node 24.22.1 and npm 11.6.2. The production bundle rendered the AquaWise Tunisia home page at a 390 px viewport without browser errors or horizontal overflow.
- [Diagrams](Documentation/Diagrams/README.md) contain ten editable Mermaid files and ten SVG exports. The set covers architecture, six class models, two communication sequences and the farmer workflow.
- [API contracts](Documentation/API-Contracts/README.md) describe draft REST endpoints, access, failures and RabbitMQ events.
- The [editable technical report](Documentation/Technical-Document/Validation-1.md) and [PDF](Documentation/Technical-Document/Validation-1.pdf) cover the requested design topics. The PDF was rendered and reviewed.
- The [11-slide English presentation](Documentation/Presentation/AquaWise-Tunisia-Validation-1.pptx) includes timed notes for approximately ten minutes. The exported file passed presentation validation and was rendered for review.
- [Team plan](Documentation/TEAM-PLAN.md) links all six GitHub issues. The repository permissions response confirmed push and admin access.

### Evaluation checklist

| Part | Criterion | Evidence |
| --- | --- | --- |
| Team / 12 | Idea and functional analysis | Problem, target roles, example scenario and requirements in report |
| Team / 12 | Decomposition | Six service boundaries and conceptual class diagrams |
| Team / 12 | Data ownership and communication | Private stores, interaction inventory and two sequence diagrams |
| Team / 12 | Architecture | Target diagram and separate evidence of running skeletons |
| Team / 12 | GitHub and documentation | Dedicated branch, six issues and organized documentation |
| Team / 12 | Presentation | Rendered English deck and notes |
| Individual / 8 | Service design and communication | One proposed presenter per service, class model, contract and question prompt |
| Individual / 8 | Initialized project | Each service compiled and answered a health request |
| Individual / 8 | Genuine Git contribution and defense | Student evidence and rehearsal remain open |

## CREATED BUT NOT VERIFIED

- API behavior, data models and failure policies are design proposals pending review. Only the independent startup and health paths are implemented.
- The target runtime includes Gateway, Eureka, Config, Keycloak, MySQL, MongoDB, OpenFeign, RabbitMQ, Docker Compose and Swagger/OpenAPI. These integrations are planned. Docker Compose CLI was installed but the Docker Desktop Linux engine was unavailable.
- The Nabeul scenario is illustrative. Confirm the forecast provider, freshness thresholds, agronomic method, tariff source and resource rules before relying on estimates or cost reports.
- Speaker notes target ten minutes. The six-person rehearsal and assessment remain to be performed.
- The architecture overview draws the representative Gateway-to-MS5 route and representative service calls. Use the interaction inventory for the full routing matrix and the SVG for readable architecture detail during questions.

## BLOCKED / REQUIRES USER ACTION

1. Create a private GitHub Project in the repository owner's account, or authorize a credential with Projects write permissions. The Projects GraphQL preflight returned `INSUFFICIENT_SCOPES` for `read:project` using the available credential. Add issues #1–#6 and configure To Do, In Progress, In Review and Done.
2. Confirm the six students' names and handles, assign issues and designate the User & Access presenter. Slot 1 is proposed for User & Access. Invite teammates through repository access settings if needed.
3. Each student should use their own Git identity for genuine work and pull requests, then rehearse their service and the corresponding technical question in the team plan.
4. The official evaluation grid and deliverables PDFs were unavailable in the inspected Documents and attachment directories. Compare this package with those PDFs when available and review the architecture with the professor before implementing business logic.
5. Submit the approved files to Blackboard through the team’s university account.

## Git and file inventory

The initial Session 4 package was committed on `project_presentation`, based on scaffold commit `7a6897c`. The initial package is at commit 2fdb299. The final service-name updates and simplified home page are local changes awaiting review. The inventory below records the initial package paths with updated service names.

The following paths are relative to the repository root. A is added and M is modified.

```text
M	.gitignore
M	AGENTS.md
M	README.md
A Backend/user-access-service/README.md
A Backend/user-access-service/pom.xml
A Backend/user-access-service/src/main/java/tn/aquawise/useraccess/UserAccessApplication.java
A Backend/user-access-service/src/main/resources/application.properties
A Backend/user-access-service/src/test/java/tn/aquawise/useraccess/UserAccessApplicationTest.java
A Backend/farm-field-service/README.md
A Backend/farm-field-service/pom.xml
A Backend/farm-field-service/src/main/java/tn/aquawise/farm/FarmApplication.java
A Backend/farm-field-service/src/main/resources/application.properties
A Backend/farm-field-service/src/test/java/tn/aquawise/farm/FarmApplicationTest.java
A Backend/crop-soil-service/README.md
A Backend/crop-soil-service/pom.xml
A Backend/crop-soil-service/src/main/java/tn/aquawise/cropsoil/CropSoilApplication.java
A Backend/crop-soil-service/src/main/resources/application.properties
A Backend/crop-soil-service/src/test/java/tn/aquawise/cropsoil/CropSoilApplicationTest.java
A Backend/weather-climate-service/README.md
A Backend/weather-climate-service/pom.xml
A Backend/weather-climate-service/src/main/java/tn/aquawise/weather/WeatherApplication.java
A Backend/weather-climate-service/src/main/resources/application.properties
A Backend/weather-climate-service/src/test/java/tn/aquawise/weather/WeatherApplicationTest.java
A Backend/smart-irrigation-service/README.md
A Backend/smart-irrigation-service/pom.xml
A Backend/smart-irrigation-service/src/main/java/tn/aquawise/irrigation/IrrigationApplication.java
A Backend/smart-irrigation-service/src/main/resources/application.properties
A Backend/smart-irrigation-service/src/test/java/tn/aquawise/irrigation/IrrigationApplicationTest.java
A Backend/water-consumption-analytics-service/README.md
A Backend/water-consumption-analytics-service/pom.xml
A Backend/water-consumption-analytics-service/src/main/java/tn/aquawise/analytics/AnalyticsApplication.java
A Backend/water-consumption-analytics-service/src/main/resources/application.properties
A Backend/water-consumption-analytics-service/src/test/java/tn/aquawise/analytics/AnalyticsApplicationTest.java
A CONTRIBUTING.md
A Documentation/API-Contracts/README.md
A Documentation/API-Contracts/user-access-service.md
A Documentation/API-Contracts/events.md
A Documentation/API-Contracts/farm-field-service.md
A Documentation/API-Contracts/crop-soil-service.md
A Documentation/API-Contracts/weather-climate-service.md
A Documentation/API-Contracts/smart-irrigation-service.md
A Documentation/API-Contracts/water-consumption-analytics-service.md
A Documentation/Diagrams/01-architecture.mmd
A Documentation/Diagrams/01-architecture.svg
A Documentation/Diagrams/02-user-access-service.mmd
A Documentation/Diagrams/02-user-access-service.svg
A Documentation/Diagrams/03-farm-field-service.mmd
A Documentation/Diagrams/03-farm-field-service.svg
A Documentation/Diagrams/04-crop-soil-service.mmd
A Documentation/Diagrams/04-crop-soil-service.svg
A Documentation/Diagrams/05-weather-climate-service.mmd
A Documentation/Diagrams/05-weather-climate-service.svg
A Documentation/Diagrams/06-smart-irrigation-service.mmd
A Documentation/Diagrams/06-smart-irrigation-service.svg
A Documentation/Diagrams/07-water-consumption-analytics-service.mmd
A Documentation/Diagrams/07-water-consumption-analytics-service.svg
A Documentation/Diagrams/08-synchronous.mmd
A Documentation/Diagrams/08-synchronous.svg
A Documentation/Diagrams/09-asynchronous.mmd
A Documentation/Diagrams/09-asynchronous.svg
A Documentation/Diagrams/10-farmer-workflow.mmd
A Documentation/Diagrams/10-farmer-workflow.svg
A Documentation/Diagrams/README.md
A Documentation/Presentation/AquaWise-Tunisia-Validation-1.pptx
A Documentation/TEAM-PLAN.md
A Documentation/Technical-Document/Validation-1.md
A Documentation/Technical-Document/Validation-1.pdf
A Frontend/.editorconfig
A Frontend/.gitignore
A Frontend/.prettierrc
A Frontend/README.md
A Frontend/angular.json
A Frontend/package-lock.json
A Frontend/package.json
A Frontend/src/app/app.config.ts
A Frontend/src/app/app.css
A Frontend/src/app/app.html
A Frontend/src/app/app.ts
A Frontend/src/index.html
A Frontend/src/main.ts
A Frontend/src/styles.css
A Frontend/tsconfig.app.json
A Frontend/tsconfig.json
A Frontend/tsconfig.spec.json
A Infrastructure/README.md
A VALIDATION1_STATUS.md
```

## Final architecture rename verification

The six service directories now use descriptive names without MS prefixes. MS1 is User & Access Management and MS2–MS6 follow the final team architecture. User & Access replaces the earlier shared-service designation. Class models, contracts, README and presentation labels use the new service identities.

All six renamed Maven projects passed clean verify with one HTTP startup test each, zero errors and zero failures. Ports remain 8081–8086. The frontend home page now displays AquaWise Tunisia and hello. Existing edits in Frontend/angular.json and Frontend/package-lock.json were preserved byte for byte.

The six previously created GitHub issue titles still reflect the earlier numbering. Their links remain valid. Update their titles when remote changes are approved.
