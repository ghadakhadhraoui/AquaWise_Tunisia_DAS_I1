# Validation 1 migration record

Date 17 November 2026. The user authorized replacement of the business design and a local migration commit. This record describes the obsolete design only for traceability.

## Recovery and scope

The clean starting checkout was user-access-service at 0dd0c55. Recovery tag checkpoint/pre-architecture-migration-2026-11-17 points to that commit. The migration branch starts from project_presentation at 62beb5e, which contains the shared six-service hello scaffold and the latest presentation README. Module and frontend branch tips remain intact. No shared branches are merged or renamed. Source branches provide working hello controllers and the Angular status page by explicit file extraction.

Remote main advanced to dd9255a with a README edit. It still has the initial scaffold and has not been overwritten or used as the migration base. Only the migration branch receives the changes below.

## Changes identified before editing

| Existing material | Action | Reason |
| --- | --- | --- |
| Six Maven projects, Web MVC, Actuator, Java 21, tests | Retain and move by student slot | Preserve working initialization and hello ports 8081–8086 |
| Old Java package names and application names | Rename with project directories | Remove obsolete domain names from runnable modules |
| Angular status checks and proxy | Retain six hello calls and refresh behavior | Keep working HTTP integration |
| Old Python weather sample and Angular weather sections | Retire on migration branch | Weather intelligence is now MS2; proposed Python screening belongs to MS6 |
| Existing FastAPI runtime dependency | Retain in shared Python initialization | Model and inference API remain proposed; no fabricated screening response |
| Eleven old diagrams and exports | Replace only after successful rendering of new diagrams | Previous data ownership and request flows are obsolete |
| API contracts, data model, report, defense guide, slides, team plan | Rewrite | Scope, units, APIs, events and ownership changed |
| References and professor documents | Copy unchanged with SHA-256 manifest | Make the design traceable and keep original author claims identifiable |
| Git history and teammates' branches | Retain | Recovery and authentic contributions |

## Module mapping

| Slot | Previous directory and branch | New directory on migration branch |
| --- | --- | --- |
| MS1 | `user-access-service` | `farm-plot-service` |
| MS2 | `farm-field-service` | `agro-environment-service` |
| MS3 | `crop-soil-service` | `crop-suitability-service` |
| MS4 | `weather-climate-service` | `water-demand-service` |
| MS5 | `smart-irrigation-service` | `water-budget-service` |
| MS6 | `water-consumption-analytics-service` | `irrigation-journal-service` |

The old User & Access, Farm & Field, Crop & Soil, Weather & Climate Intelligence, Smart Irrigation Planning and Water Consumption meanings are superseded. Domain features in the old diagrams were design proposals, not implemented Java entities. Keycloak now owns identity; MS1 owns farms and plots. Existing module branches still contain their historical meanings until the team approves a rollout. Future module branch names and redistribution require a team decision.

## Inspection findings

The initial user-access-service checkout contained 104 tracked files. The presentation branch used as the migration base contained 109 tracked files; the final migrated tree contains 145 files. All six projects used Spring Boot 4.0.9, Java 21 and one health-check test each. The presentation contained 11 slides with speaker notes, including obsolete roles, measured-use language and MongoDB ownership for MS6. No use-case diagram separate from the farmer workflow was found. Docker Compose, Gateway, Eureka, Config Server, Keycloak, business repositories and business REST APIs were absent.

Only two Git author identities appear, both associated with the repository owner. This is not evidence of six students' personal contributions. Names and handles remain unassigned. GitHub connector metadata returned 404 and issue search returned 422, so public visibility, collaborator permissions, current issues and a project board are NOT VERIFIED. Git fetch succeeded. Historical issue links are retained in the team plan with a warning to review their obsolete titles.

Both professor PDFs and the original AWD deck were located in Downloads. The handbooks reference a module sheet; no module sheet was found in the inspected repository or Downloads search. Claims attributed only to that sheet are reference-author claims, not independently verified course requirements.

## Reference reconciliation

The architecture overview is superseded by the shared rules where the latter explicitly propose additions. Such changes remain PROPOSED and require team acceptance. The handbooks and original files are copied without edits. Corrections and unresolved points are recorded in REFERENCE-DECISIONS.md. Imported illustrative API examples and teaching values are not execution evidence.

## Final migration result

Six service folders/packages/application names were renamed by student slot, preserving hello messages, default ports, Maven configuration and existing tests. The presentation branch's six-controller scaffold was reused. The latest Angular status implementation was taken from angular-frontend; only module labels and retirement of the obsolete weather sections/proxy calls change its behavior. Shared FastAPI initialization reports modelLoaded false. No disease result is fabricated.

Fourteen replacement Mermaid/SVG pairs were rendered and inspected before eleven obsolete pairs were retired. The MS4 slide overview deliberately shows selected fields; its full UML remains separate. All business designs, contracts, documentation and notes now follow the new domain. Original reference copies are untouched. The editable report uses LaTeX, with a companion architecture PNG. Its PDF is generated from the same report content, with LaTeX compilation subsequently verified using Tectonic 0.17.0.

Obsolete-name searches permit historical branch names in AGENTS.md, this migration record, source provenance and explicitly historical recovery references. Immutable source handbooks contain original proposal filenames and historical statements. Those are retained for provenance, not presented as implementation. Old API contracts, old diagram pairs and superseded presentation/report contents were intentionally replaced. No teammate branch or history was deleted.

## Before file tree

Tracked files at project_presentation 62beb5e, before edits:

```text
.gitignore
AGENTS.md
Backend/crop-soil-service/.gitkeep
Backend/crop-soil-service/README.md
Backend/crop-soil-service/pom.xml
Backend/crop-soil-service/src/main/java/tn/aquawise/cropsoil/Controller.java
Backend/crop-soil-service/src/main/java/tn/aquawise/cropsoil/CropSoilApplication.java
Backend/crop-soil-service/src/main/resources/application.properties
Backend/crop-soil-service/src/test/java/tn/aquawise/cropsoil/CropSoilApplicationTest.java
Backend/farm-field-service/.gitkeep
Backend/farm-field-service/README.md
Backend/farm-field-service/pom.xml
Backend/farm-field-service/src/main/java/tn/aquawise/farm/Controller.java
Backend/farm-field-service/src/main/java/tn/aquawise/farm/FarmApplication.java
Backend/farm-field-service/src/main/resources/application.properties
Backend/farm-field-service/src/test/java/tn/aquawise/farm/FarmApplicationTest.java
Backend/smart-irrigation-service/.gitkeep
Backend/smart-irrigation-service/README.md
Backend/smart-irrigation-service/pom.xml
Backend/smart-irrigation-service/src/main/java/tn/aquawise/irrigation/Controller.java
Backend/smart-irrigation-service/src/main/java/tn/aquawise/irrigation/IrrigationApplication.java
Backend/smart-irrigation-service/src/main/resources/application.properties
Backend/smart-irrigation-service/src/test/java/tn/aquawise/irrigation/IrrigationApplicationTest.java
Backend/user-access-service/.gitkeep
Backend/user-access-service/README.md
Backend/user-access-service/pom.xml
Backend/user-access-service/src/main/java/tn/aquawise/useraccess/Controller.java
Backend/user-access-service/src/main/java/tn/aquawise/useraccess/UserAccessApplication.java
Backend/user-access-service/src/main/resources/application.properties
Backend/user-access-service/src/test/java/tn/aquawise/useraccess/UserAccessApplicationTest.java
Backend/water-consumption-analytics-service/.gitkeep
Backend/water-consumption-analytics-service/README.md
Backend/water-consumption-analytics-service/pom.xml
Backend/water-consumption-analytics-service/src/main/java/tn/aquawise/analytics/AnalyticsApplication.java
Backend/water-consumption-analytics-service/src/main/java/tn/aquawise/analytics/Controller.java
Backend/water-consumption-analytics-service/src/main/resources/application.properties
Backend/water-consumption-analytics-service/src/test/java/tn/aquawise/analytics/AnalyticsApplicationTest.java
Backend/weather-climate-service/.gitkeep
Backend/weather-climate-service/README.md
Backend/weather-climate-service/pom.xml
Backend/weather-climate-service/src/main/java/tn/aquawise/weather/Controller.java
Backend/weather-climate-service/src/main/java/tn/aquawise/weather/WeatherApplication.java
Backend/weather-climate-service/src/main/resources/application.properties
Backend/weather-climate-service/src/test/java/tn/aquawise/weather/WeatherApplicationTest.java
CONTRIBUTING.md
Documentation/API-Contracts/.gitkeep
Documentation/API-Contracts/README.md
Documentation/API-Contracts/crop-soil-service.md
Documentation/API-Contracts/events.md
Documentation/API-Contracts/farm-field-service.md
Documentation/API-Contracts/smart-irrigation-service.md
Documentation/API-Contracts/user-access-service.md
Documentation/API-Contracts/water-consumption-analytics-service.md
Documentation/API-Contracts/weather-climate-service.md
Documentation/DATA-MODEL.md
Documentation/Diagrams/.gitkeep
Documentation/Diagrams/01-architecture.mmd
Documentation/Diagrams/01-architecture.svg
Documentation/Diagrams/02-user-access-service.mmd
Documentation/Diagrams/02-user-access-service.svg
Documentation/Diagrams/03-farm-field-service.mmd
Documentation/Diagrams/03-farm-field-service.svg
Documentation/Diagrams/04-crop-soil-service.mmd
Documentation/Diagrams/04-crop-soil-service.svg
Documentation/Diagrams/05-weather-climate-service.mmd
Documentation/Diagrams/05-weather-climate-service.svg
Documentation/Diagrams/06-smart-irrigation-service.mmd
Documentation/Diagrams/06-smart-irrigation-service.svg
Documentation/Diagrams/07-water-consumption-analytics-service.mmd
Documentation/Diagrams/07-water-consumption-analytics-service.svg
Documentation/Diagrams/08-synchronous.mmd
Documentation/Diagrams/08-synchronous.svg
Documentation/Diagrams/09-asynchronous.mmd
Documentation/Diagrams/09-asynchronous.svg
Documentation/Diagrams/10-farmer-workflow.mmd
Documentation/Diagrams/10-farmer-workflow.svg
Documentation/Diagrams/11-presentation-architecture.mmd
Documentation/Diagrams/11-presentation-architecture.svg
Documentation/Diagrams/README.md
Documentation/Presentation/.gitkeep
Documentation/Presentation/AquaWise-Tunisia-Validation-1.pptx
Documentation/SESSION4_DEFENSE_GUIDE.md
Documentation/SESSION4_DESIGN_REVIEW.md
Documentation/TEAM-PLAN.md
Documentation/Technical-Document/.gitkeep
Documentation/Technical-Document/Validation-1.md
Documentation/Technical-Document/Validation-1.pdf
Frontend/.editorconfig
Frontend/.gitignore
Frontend/.gitkeep
Frontend/.prettierrc
Frontend/README.md
Frontend/angular.json
Frontend/package-lock.json
Frontend/package.json
Frontend/src/app/app.config.ts
Frontend/src/app/app.css
Frontend/src/app/app.html
Frontend/src/app/app.ts
Frontend/src/index.html
Frontend/src/main.ts
Frontend/src/styles.css
Frontend/tsconfig.app.json
Frontend/tsconfig.json
Frontend/tsconfig.spec.json
Infrastructure/.gitkeep
Infrastructure/README.md
README.md
VALIDATION1_STATUS.md

```

## After file tree

Current tracked and intended new files, excluding ignored build output:

```text
.gitattributes
.gitignore
AGENTS.md
Backend/agro-environment-service/.gitkeep
Backend/agro-environment-service/README.md
Backend/agro-environment-service/pom.xml
Backend/agro-environment-service/src/main/java/tn/aquawise/environment/AgroEnvironmentApplication.java
Backend/agro-environment-service/src/main/java/tn/aquawise/environment/Controller.java
Backend/agro-environment-service/src/main/resources/application.properties
Backend/agro-environment-service/src/test/java/tn/aquawise/environment/AgroEnvironmentApplicationTest.java
Backend/crop-suitability-service/.gitkeep
Backend/crop-suitability-service/README.md
Backend/crop-suitability-service/pom.xml
Backend/crop-suitability-service/src/main/java/tn/aquawise/cropsuitability/Controller.java
Backend/crop-suitability-service/src/main/java/tn/aquawise/cropsuitability/CropSuitabilityApplication.java
Backend/crop-suitability-service/src/main/resources/application.properties
Backend/crop-suitability-service/src/test/java/tn/aquawise/cropsuitability/CropSuitabilityApplicationTest.java
Backend/farm-plot-service/.gitkeep
Backend/farm-plot-service/README.md
Backend/farm-plot-service/pom.xml
Backend/farm-plot-service/src/main/java/tn/aquawise/farmplot/Controller.java
Backend/farm-plot-service/src/main/java/tn/aquawise/farmplot/FarmPlotApplication.java
Backend/farm-plot-service/src/main/resources/application.properties
Backend/farm-plot-service/src/test/java/tn/aquawise/farmplot/FarmPlotApplicationTest.java
Backend/irrigation-journal-service/.gitkeep
Backend/irrigation-journal-service/README.md
Backend/irrigation-journal-service/pom.xml
Backend/irrigation-journal-service/src/main/java/tn/aquawise/journal/Controller.java
Backend/irrigation-journal-service/src/main/java/tn/aquawise/journal/IrrigationJournalApplication.java
Backend/irrigation-journal-service/src/main/resources/application.properties
Backend/irrigation-journal-service/src/test/java/tn/aquawise/journal/IrrigationJournalApplicationTest.java
Backend/shared-leaf-screening/README.md
Backend/shared-leaf-screening/app.py
Backend/shared-leaf-screening/requirements.txt
Backend/water-budget-service/.gitkeep
Backend/water-budget-service/README.md
Backend/water-budget-service/pom.xml
Backend/water-budget-service/src/main/java/tn/aquawise/waterbudget/Controller.java
Backend/water-budget-service/src/main/java/tn/aquawise/waterbudget/WaterBudgetApplication.java
Backend/water-budget-service/src/main/resources/application.properties
Backend/water-budget-service/src/test/java/tn/aquawise/waterbudget/WaterBudgetApplicationTest.java
Backend/water-demand-service/.gitkeep
Backend/water-demand-service/README.md
Backend/water-demand-service/pom.xml
Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/Controller.java
Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/WaterDemandApplication.java
Backend/water-demand-service/src/main/resources/application.properties
Backend/water-demand-service/src/test/java/tn/aquawise/waterdemand/WaterDemandApplicationTest.java
CONTRIBUTING.md
Documentation/API-Contracts/.gitkeep
Documentation/API-Contracts/README.md
Documentation/API-Contracts/agro-environment-service.md
Documentation/API-Contracts/crop-suitability-service.md
Documentation/API-Contracts/events.md
Documentation/API-Contracts/farm-plot-service.md
Documentation/API-Contracts/irrigation-journal-service.md
Documentation/API-Contracts/shared-leaf-screening.md
Documentation/API-Contracts/water-budget-service.md
Documentation/API-Contracts/water-demand-service.md
Documentation/DATA-MODEL.md
Documentation/DELIVERABLES.md
Documentation/DEMO.md
Documentation/Diagrams/.gitkeep
Documentation/Diagrams/01-architecture.mmd
Documentation/Diagrams/01-architecture.svg
Documentation/Diagrams/02-farm-plot-service.mmd
Documentation/Diagrams/02-farm-plot-service.svg
Documentation/Diagrams/03-agro-environment-service.mmd
Documentation/Diagrams/03-agro-environment-service.svg
Documentation/Diagrams/04-crop-suitability-service.mmd
Documentation/Diagrams/04-crop-suitability-service.svg
Documentation/Diagrams/05-water-demand-service.mmd
Documentation/Diagrams/05-water-demand-service.svg
Documentation/Diagrams/06-water-budget-service.mmd
Documentation/Diagrams/06-water-budget-service.svg
Documentation/Diagrams/07-irrigation-journal-service.mmd
Documentation/Diagrams/07-irrigation-journal-service.svg
Documentation/Diagrams/08-synchronous.mmd
Documentation/Diagrams/08-synchronous.svg
Documentation/Diagrams/09-asynchronous.mmd
Documentation/Diagrams/09-asynchronous.svg
Documentation/Diagrams/10-farmer-workflow.mmd
Documentation/Diagrams/10-farmer-workflow.svg
Documentation/Diagrams/11-python-integration.mmd
Documentation/Diagrams/11-python-integration.svg
Documentation/Diagrams/12-presentation-architecture.mmd
Documentation/Diagrams/12-presentation-architecture.svg
Documentation/Diagrams/13-rest-dependencies.mmd
Documentation/Diagrams/13-rest-dependencies.svg
Documentation/Diagrams/14-water-demand-overview.mmd
Documentation/Diagrams/14-water-demand-overview.svg
Documentation/Diagrams/README.md
Documentation/MIGRATION-REPORT.md
Documentation/Presentation/.gitkeep
Documentation/Presentation/AquaWise-Tunisia-Validation-1.pptx
Documentation/REFERENCE-DECISIONS.md
Documentation/References/00_AquaWise_Shared_Integration_Rules.md
Documentation/References/01_MS1_Farm_and_Plot_Student_Handbook.md
Documentation/References/02_MS2_Agro_Environment_Student_Handbook.md
Documentation/References/03_MS3_Crop_Suitability_and_Seasons_Student_Handbook.md
Documentation/References/04_MS4_Water_Demand_Estimates_Student_Handbook.md
Documentation/References/05_MS5_Seasonal_Water_Budget_and_Supply_Student_Handbook.md
Documentation/References/06_MS6_Irrigation_Journal_and_Analytics_Student_Handbook.md
Documentation/References/07_SHARED_Python_Plant_Disease_Screening_Handbook.md
Documentation/References/AWD_Required_Deliverables.pdf
Documentation/References/AquaWise_Architecture_Proposed_v1.md
Documentation/References/MANIFEST.json
Documentation/References/Presentation_MiniProject_AWD_2026_2027_EN.pptx
Documentation/References/README.md
Documentation/References/Validation1_Evaluation_Grid.pdf
Documentation/SESSION4_DEFENSE_GUIDE.md
Documentation/SESSION4_DESIGN_REVIEW.md
Documentation/SUBMISSION.md
Documentation/TEAM-PLAN.md
Documentation/Technical-Document/.gitkeep
Documentation/Technical-Document/README.md
Documentation/Technical-Document/Validation-1.md
Documentation/Technical-Document/Validation-1.pdf
Documentation/Technical-Document/Validation-1.tex
Documentation/Technical-Document/architecture.png
Documentation/VALIDATION1-CHECKLIST.md
Documentation/VERIFICATION.md
Frontend/.editorconfig
Frontend/.gitignore
Frontend/.gitkeep
Frontend/.prettierrc
Frontend/README.md
Frontend/angular.json
Frontend/package-lock.json
Frontend/package.json
Frontend/proxy.conf.json
Frontend/src/app/app.config.ts
Frontend/src/app/app.css
Frontend/src/app/app.html
Frontend/src/app/app.ts
Frontend/src/index.html
Frontend/src/main.ts
Frontend/src/styles.css
Frontend/tsconfig.app.json
Frontend/tsconfig.json
Frontend/tsconfig.spec.json
Infrastructure/.gitkeep
Infrastructure/README.md
README.md
VALIDATION1_STATUS.md
```

## Final audit checks

All twelve original reference files match source SHA-256 hashes in both the working tree and Git index. References retain their original bytes through Git attributes, including original line endings. PDF, PPTX and PNG files are marked binary. The credential-pattern scan found no private-key blocks, known GitHub/PAT, AWS access-key or Slack-token signatures in selected text files. This is a focused signature scan, not a guarantee against every possible secret format.

No target, node_modules, dist, Angular cache, Python environment, class, log or scratch ZIP is selected for commit. Markdown local-file link checks passed. Business-name searches found no obsolete design terms in current code or design documents outside the preserved reference archive and this explicit migration history. Historical branch names remain in workflow/recovery notes. Presentation slides and notes contain the new service names.

Deleted API files and diagram pairs were checked against their handbook-based replacements. Moved Java projects retain Web MVC/Actuator dependencies and health tests; all six built and served hello. Git rename similarity may pair identical skeleton files differently in the diff, so the explicit student-slot mapping above records the intended migration. No code feature was discarded through those similarity heuristics.

Maven tests, independent startups, hello and health HTTP checks, Angular production build, six ONLINE real replies, refresh, OFFLINE transition, FastAPI initialization health, Mermaid rendering, PowerPoint package/import checks and LaTeX compilation all passed. Proposed business acceptance tests, real inference and shared infrastructure remain unexecuted. The final PDF and slides were rendered for visual inspection. Full SVG files remain the authoritative readable field diagrams; the MS4 slide overview intentionally contains selected fields.

The independent unauthenticated GitHub API metadata request returned 404. Git fetch succeeded, but public repository access, teacher collaboration, issue states and board access are unverified. No remote issue, branch or visibility setting was modified. Review the official rubric checklist and submission actions before presenting the project as ready.

## Files changed for the migration

The staged review contains 159 changed paths, including detected renames. The listing below captures every changed path before the local commit. Git may detect identical scaffold files as different rename pairs; the explicit module mapping above is authoritative.

`	ext
A	.gitattributes
M	.gitignore
M	AGENTS.md
R100	Backend/crop-soil-service/.gitkeep	Backend/agro-environment-service/.gitkeep
A	Backend/agro-environment-service/README.md
R096	Backend/smart-irrigation-service/pom.xml	Backend/agro-environment-service/pom.xml
R057	Backend/crop-soil-service/src/main/java/tn/aquawise/cropsoil/CropSoilApplication.java	Backend/agro-environment-service/src/main/java/tn/aquawise/environment/AgroEnvironmentApplication.java
R088	Backend/farm-field-service/src/main/java/tn/aquawise/farm/Controller.java	Backend/agro-environment-service/src/main/java/tn/aquawise/environment/Controller.java
R059	Backend/farm-field-service/src/main/resources/application.properties	Backend/agro-environment-service/src/main/resources/application.properties
A	Backend/agro-environment-service/src/test/java/tn/aquawise/environment/AgroEnvironmentApplicationTest.java
D	Backend/crop-soil-service/README.md
R100	Backend/farm-field-service/.gitkeep	Backend/crop-suitability-service/.gitkeep
A	Backend/crop-suitability-service/README.md
A	Backend/crop-suitability-service/pom.xml
R087	Backend/crop-soil-service/src/main/java/tn/aquawise/cropsoil/Controller.java	Backend/crop-suitability-service/src/main/java/tn/aquawise/cropsuitability/Controller.java
A	Backend/crop-suitability-service/src/main/java/tn/aquawise/cropsuitability/CropSuitabilityApplication.java
R059	Backend/crop-soil-service/src/main/resources/application.properties	Backend/crop-suitability-service/src/main/resources/application.properties
A	Backend/crop-suitability-service/src/test/java/tn/aquawise/cropsuitability/CropSuitabilityApplicationTest.java
D	Backend/farm-field-service/README.md
R100	Backend/smart-irrigation-service/.gitkeep	Backend/farm-plot-service/.gitkeep
A	Backend/farm-plot-service/README.md
R096	Backend/crop-soil-service/pom.xml	Backend/farm-plot-service/pom.xml
R089	Backend/user-access-service/src/main/java/tn/aquawise/useraccess/Controller.java	Backend/farm-plot-service/src/main/java/tn/aquawise/farmplot/Controller.java
R060	Backend/farm-field-service/src/main/java/tn/aquawise/farm/FarmApplication.java	Backend/farm-plot-service/src/main/java/tn/aquawise/farmplot/FarmPlotApplication.java
R060	Backend/user-access-service/src/main/resources/application.properties	Backend/farm-plot-service/src/main/resources/application.properties
R092	Backend/crop-soil-service/src/test/java/tn/aquawise/cropsoil/CropSoilApplicationTest.java	Backend/farm-plot-service/src/test/java/tn/aquawise/farmplot/FarmPlotApplicationTest.java
R100	Backend/user-access-service/.gitkeep	Backend/irrigation-journal-service/.gitkeep
A	Backend/irrigation-journal-service/README.md
A	Backend/irrigation-journal-service/pom.xml
R089	Backend/water-consumption-analytics-service/src/main/java/tn/aquawise/analytics/Controller.java	Backend/irrigation-journal-service/src/main/java/tn/aquawise/journal/Controller.java
A	Backend/irrigation-journal-service/src/main/java/tn/aquawise/journal/IrrigationJournalApplication.java
R052	Backend/water-consumption-analytics-service/src/main/resources/application.properties	Backend/irrigation-journal-service/src/main/resources/application.properties
R091	Backend/farm-field-service/src/test/java/tn/aquawise/farm/FarmApplicationTest.java	Backend/irrigation-journal-service/src/test/java/tn/aquawise/journal/IrrigationJournalApplicationTest.java
A	Backend/shared-leaf-screening/README.md
A	Backend/shared-leaf-screening/app.py
A	Backend/shared-leaf-screening/requirements.txt
D	Backend/smart-irrigation-service/README.md
D	Backend/user-access-service/README.md
R100	Backend/water-consumption-analytics-service/.gitkeep	Backend/water-budget-service/.gitkeep
A	Backend/water-budget-service/README.md
R096	Backend/farm-field-service/pom.xml	Backend/water-budget-service/pom.xml
R088	Backend/smart-irrigation-service/src/main/java/tn/aquawise/irrigation/Controller.java	Backend/water-budget-service/src/main/java/tn/aquawise/waterbudget/Controller.java
R059	Backend/smart-irrigation-service/src/main/java/tn/aquawise/irrigation/IrrigationApplication.java	Backend/water-budget-service/src/main/java/tn/aquawise/waterbudget/WaterBudgetApplication.java
R057	Backend/smart-irrigation-service/src/main/resources/application.properties	Backend/water-budget-service/src/main/resources/application.properties
R091	Backend/smart-irrigation-service/src/test/java/tn/aquawise/irrigation/IrrigationApplicationTest.java	Backend/water-budget-service/src/test/java/tn/aquawise/waterbudget/WaterBudgetApplicationTest.java
D	Backend/water-consumption-analytics-service/README.md
D	Backend/water-consumption-analytics-service/pom.xml
D	Backend/water-consumption-analytics-service/src/main/java/tn/aquawise/analytics/AnalyticsApplication.java
D	Backend/water-consumption-analytics-service/src/test/java/tn/aquawise/analytics/AnalyticsApplicationTest.java
R100	Backend/weather-climate-service/.gitkeep	Backend/water-demand-service/.gitkeep
A	Backend/water-demand-service/README.md
R096	Backend/user-access-service/pom.xml	Backend/water-demand-service/pom.xml
R088	Backend/weather-climate-service/src/main/java/tn/aquawise/weather/Controller.java	Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/Controller.java
R059	Backend/user-access-service/src/main/java/tn/aquawise/useraccess/UserAccessApplication.java	Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/WaterDemandApplication.java
R057	Backend/weather-climate-service/src/main/resources/application.properties	Backend/water-demand-service/src/main/resources/application.properties
R091	Backend/user-access-service/src/test/java/tn/aquawise/useraccess/UserAccessApplicationTest.java	Backend/water-demand-service/src/test/java/tn/aquawise/waterdemand/WaterDemandApplicationTest.java
D	Backend/weather-climate-service/README.md
D	Backend/weather-climate-service/pom.xml
D	Backend/weather-climate-service/src/main/java/tn/aquawise/weather/WeatherApplication.java
D	Backend/weather-climate-service/src/test/java/tn/aquawise/weather/WeatherApplicationTest.java
M	CONTRIBUTING.md
M	Documentation/API-Contracts/README.md
A	Documentation/API-Contracts/agro-environment-service.md
D	Documentation/API-Contracts/crop-soil-service.md
A	Documentation/API-Contracts/crop-suitability-service.md
M	Documentation/API-Contracts/events.md
D	Documentation/API-Contracts/farm-field-service.md
A	Documentation/API-Contracts/farm-plot-service.md
A	Documentation/API-Contracts/irrigation-journal-service.md
A	Documentation/API-Contracts/shared-leaf-screening.md
D	Documentation/API-Contracts/smart-irrigation-service.md
D	Documentation/API-Contracts/user-access-service.md
A	Documentation/API-Contracts/water-budget-service.md
D	Documentation/API-Contracts/water-consumption-analytics-service.md
A	Documentation/API-Contracts/water-demand-service.md
D	Documentation/API-Contracts/weather-climate-service.md
M	Documentation/DATA-MODEL.md
A	Documentation/DELIVERABLES.md
A	Documentation/DEMO.md
M	Documentation/Diagrams/01-architecture.mmd
M	Documentation/Diagrams/01-architecture.svg
A	Documentation/Diagrams/02-farm-plot-service.mmd
A	Documentation/Diagrams/02-farm-plot-service.svg
D	Documentation/Diagrams/02-user-access-service.mmd
D	Documentation/Diagrams/02-user-access-service.svg
A	Documentation/Diagrams/03-agro-environment-service.mmd
A	Documentation/Diagrams/03-agro-environment-service.svg
D	Documentation/Diagrams/03-farm-field-service.mmd
D	Documentation/Diagrams/03-farm-field-service.svg
D	Documentation/Diagrams/04-crop-soil-service.mmd
D	Documentation/Diagrams/04-crop-soil-service.svg
A	Documentation/Diagrams/04-crop-suitability-service.mmd
A	Documentation/Diagrams/04-crop-suitability-service.svg
A	Documentation/Diagrams/05-water-demand-service.mmd
A	Documentation/Diagrams/05-water-demand-service.svg
D	Documentation/Diagrams/05-weather-climate-service.mmd
D	Documentation/Diagrams/05-weather-climate-service.svg
D	Documentation/Diagrams/06-smart-irrigation-service.mmd
D	Documentation/Diagrams/06-smart-irrigation-service.svg
A	Documentation/Diagrams/06-water-budget-service.mmd
A	Documentation/Diagrams/06-water-budget-service.svg
A	Documentation/Diagrams/07-irrigation-journal-service.mmd
A	Documentation/Diagrams/07-irrigation-journal-service.svg
D	Documentation/Diagrams/07-water-consumption-analytics-service.mmd
D	Documentation/Diagrams/07-water-consumption-analytics-service.svg
M	Documentation/Diagrams/08-synchronous.mmd
M	Documentation/Diagrams/08-synchronous.svg
M	Documentation/Diagrams/09-asynchronous.mmd
M	Documentation/Diagrams/09-asynchronous.svg
M	Documentation/Diagrams/10-farmer-workflow.mmd
M	Documentation/Diagrams/10-farmer-workflow.svg
D	Documentation/Diagrams/11-presentation-architecture.mmd
D	Documentation/Diagrams/11-presentation-architecture.svg
A	Documentation/Diagrams/11-python-integration.mmd
A	Documentation/Diagrams/11-python-integration.svg
A	Documentation/Diagrams/12-presentation-architecture.mmd
A	Documentation/Diagrams/12-presentation-architecture.svg
A	Documentation/Diagrams/13-rest-dependencies.mmd
A	Documentation/Diagrams/13-rest-dependencies.svg
A	Documentation/Diagrams/14-water-demand-overview.mmd
A	Documentation/Diagrams/14-water-demand-overview.svg
M	Documentation/Diagrams/README.md
A	Documentation/MIGRATION-REPORT.md
M	Documentation/Presentation/AquaWise-Tunisia-Validation-1.pptx
A	Documentation/REFERENCE-DECISIONS.md
A	Documentation/References/00_AquaWise_Shared_Integration_Rules.md
A	Documentation/References/01_MS1_Farm_and_Plot_Student_Handbook.md
A	Documentation/References/02_MS2_Agro_Environment_Student_Handbook.md
A	Documentation/References/03_MS3_Crop_Suitability_and_Seasons_Student_Handbook.md
A	Documentation/References/04_MS4_Water_Demand_Estimates_Student_Handbook.md
A	Documentation/References/05_MS5_Seasonal_Water_Budget_and_Supply_Student_Handbook.md
A	Documentation/References/06_MS6_Irrigation_Journal_and_Analytics_Student_Handbook.md
A	Documentation/References/07_SHARED_Python_Plant_Disease_Screening_Handbook.md
A	Documentation/References/AWD_Required_Deliverables.pdf
A	Documentation/References/AquaWise_Architecture_Proposed_v1.md
A	Documentation/References/MANIFEST.json
A	Documentation/References/Presentation_MiniProject_AWD_2026_2027_EN.pptx
A	Documentation/References/README.md
A	Documentation/References/Validation1_Evaluation_Grid.pdf
M	Documentation/SESSION4_DEFENSE_GUIDE.md
M	Documentation/SESSION4_DESIGN_REVIEW.md
A	Documentation/SUBMISSION.md
M	Documentation/TEAM-PLAN.md
A	Documentation/Technical-Document/README.md
M	Documentation/Technical-Document/Validation-1.md
M	Documentation/Technical-Document/Validation-1.pdf
A	Documentation/Technical-Document/Validation-1.tex
A	Documentation/Technical-Document/architecture.png
A	Documentation/VALIDATION1-CHECKLIST.md
A	Documentation/VERIFICATION.md
M	Frontend/README.md
M	Frontend/angular.json
A	Frontend/proxy.conf.json
M	Frontend/src/app/app.css
M	Frontend/src/app/app.html
M	Frontend/src/app/app.ts
M	Infrastructure/README.md
M	README.md
M	VALIDATION1_STATUS.md
`
