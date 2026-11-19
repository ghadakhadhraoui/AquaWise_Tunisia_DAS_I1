# AquaWise Tunisia

AquaWise Tunisia is an academic project for farmers who need to understand crop water demand, organize water deliveries and keep an irrigation journal. A farmer registers a farm and plots, reviews environmental context and crop options, requests reference water-demand estimates, and compares those estimates with declared irrigation records.

This branch contains the revised Session 4 design and the existing application initialization demo. The business features described below are PROPOSED. The six hello endpoints and Angular status checks are the implemented demo. See [verification](Documentation/VERIFICATION.md) for actual results and [open decisions](Documentation/REFERENCE-DECISIONS.md) for questions requiring approval.

## Services

| Module | Responsibility | Project | Port | Proposed MySQL database |
| --- | --- | --- | --- | --- |
| MS1 | Farm & Plot Management | `Backend/farm-plot-service/` | 8081 | `farm_db` |
| MS2 | Agro-Environment | `Backend/agro-environment-service/` | 8082 | `environment_db` |
| MS3 | Crop Suitability & Seasons | `Backend/crop-suitability-service/` | 8083 | `crop_db` |
| MS4 | Water Demand Estimates | `Backend/water-demand-service/` | 8084 | `water_estimate_db` |
| MS5 | Seasonal Water Budget & Supply | `Backend/water-budget-service/` | 8085 | `supply_db` |
| MS6 | Irrigation Journal & Analytics | `Backend/irrigation-journal-service/` | 8086 | `journal_db` |

The shared [Python component](Backend/shared-leaf-screening/README.md) is initialized separately. Pretrained leaf screening and its MS6 caller remain proposed. Keycloak handles login and JWT issuance. MS1 handles farm and plot ownership.

## Run the initialization demo

Use JDK 17 and Maven 3.9 or later. Run commands from the repository root on this migration branch. Each service has an independent Maven project.

```powershell
git switch migration/validation1-new-architecture-2026-11-17
mvn -f Backend/farm-plot-service/pom.xml clean verify
mvn -f Backend/farm-plot-service/pom.xml spring-boot:run
```

Open http://localhost:8081/hello for `Hello from MS1`. For MS2 through MS6, replace farm-plot-service with the directory in the table and use ports 8082 through 8086. All six applications are present on this migration branch, so use one terminal per service. Their health route is /actuator/health. No database is required for hello. For discovery, start the [Eureka registry](Infrastructure/eureka-server/README.md) first on port 8761, then start the six services. To run hello independently without registry connection attempts, append "-Dspring-boot.run.arguments=--eureka.client.enabled=false" to the service run command. Stop an earlier process with Ctrl+C before restarting on its port.

With Node.js 24 and npm, run the dashboard in a seventh terminal:

```powershell
cd Frontend
npm ci
npm start
```

Open http://localhost:4200. The existing development proxy calls the six real hello endpoints and shows ONLINE or OFFLINE. Gateway routing and protected business screens remain proposed.

## Repository layout

```text
Backend/                         Six Spring Boot projects and shared FastAPI initialization
Frontend/                        Angular status demo
Documentation/References/        Original handbooks and professor requirements
Documentation/Presentation/      Session 4 slides with speaker notes
Documentation/Diagrams/          Editable Mermaid sources and SVG exports
Documentation/API-Contracts/     Proposed business endpoints and events
Documentation/Technical-Document/ Editable technical report and PDF
Infrastructure/                  Eureka registry and proposed platform design
```

## Validation documents

- [Technical report](Documentation/Technical-Document/Validation-1.md), [editable LaTeX](Documentation/Technical-Document/Validation-1.tex) and [PDF](Documentation/Technical-Document/Validation-1.pdf)
- [Presentation](Documentation/Presentation/AquaWise-Tunisia-Validation-1.pptx), [defense guide](Documentation/SESSION4_DEFENSE_GUIDE.md) and [team allocation](Documentation/TEAM-PLAN.md)
- [Architecture and diagrams](Documentation/Diagrams/README.md), [data model](Documentation/DATA-MODEL.md) and [contracts](Documentation/API-Contracts/README.md)
- [Migration record](Documentation/MIGRATION-REPORT.md), [rubric audit](Documentation/VALIDATION1-CHECKLIST.md) and [submission checklist](Documentation/SUBMISSION.md)

## Team and Git workflow

Six student slots are defined in the team plan. Their real names, GitHub handles and shared-task assignments still need confirmation. Existing Git history contains two author identities associated with the repository owner; it does not establish six personal contributions.

The migration is isolated on its own branch. Existing module branches remain recoverable and retain the previous design. Review [AGENTS.md](AGENTS.md) and [contribution conventions](CONTRIBUTING.md) before further changes. Professor approval and a team decision are required before business implementation and rollout of the new architecture.

## Final Validation 1 review

The team has explicitly retained migration commit 914d670, including its existing Java, Angular and Python changes. The [final design audit](Documentation/FINAL-DESIGN-AUDIT.md) records UML checks, consistency findings, official requirements and remaining actions. The [global UML use case diagram](Documentation/Diagrams/15-global-use-cases.svg) complements the farmer workflow. Further code changes and publishing require approval.
