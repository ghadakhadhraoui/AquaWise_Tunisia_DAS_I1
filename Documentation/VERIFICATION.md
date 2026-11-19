# Migration verification

Executed locally on 17 November 2026. All temporary test processes launched for the audit were stopped. Existing unrelated/demo processes were preserved.

## Spring Boot commands and results

Runtime used portable JDK 21.0.8 and Maven 3.9.11 already available in the Codex work folder. The retained project configuration is Java 21 and Spring Boot 4.0.9.

For each module, ran mvn -o -f Backend/<module>/pom.xml clean verify. This compiles main and test code, executes the existing randomized-port HTTP health test, and packages the service. Then ran java -Xmx192m -jar Backend/<module>/target/<module>-0.1.0-SNAPSHOT.jar --server.port=1808X and performed real HTTP requests to /hello and /actuator/health.

| Module | Maven verify | Fresh start | HTTP hello | HTTP health | Test port |
| --- | --- | --- | --- | --- | --- |
| MS1 farm-plot-service | PASS, 1 existing test | PASS | 200 Hello from MS1 | 200 UP | 18081 |
| MS2 agro-environment-service | PASS, 1 existing test | PASS | 200 Hello from MS2 | 200 UP | 18082 |
| MS3 crop-suitability-service | PASS, 1 existing test | PASS | 200 Hello from MS3 | 200 UP | 18083 |
| MS4 water-demand-service | PASS, 1 existing test | PASS | 200 Hello from MS4 | 200 UP | 18084 |
| MS5 water-budget-service | PASS, 1 existing test | PASS | 200 Hello from MS5 | 200 UP | 18085 |
| MS6 irrigation-journal-service | PASS, 1 existing test | PASS | 200 Hello from MS6 | 200 UP | 18086 |

Configured default ports remain 8081–8086. Temporary ports avoid disturbing processes already using default demo ports. The post-migration default-port launch was not separately repeated. Tests verify initialized HTTP behavior, not proposed business features or production security.

## Frontend and Python checks

- Ran Angular CLI build through the bundled Node runtime. PASS. Production output was 112.73 kB raw, generated under ignored Frontend/dist.
- Started the Angular development server on 14200 with a temporary proxy mapping to six freshly started migrated JARs on 18081–18086. Production proxy targets remain 8081–8086. Edge loaded the real page and verified all six new module names, all six expected hello strings and six ONLINE rows. PASS.
- Clicked Refresh status and verified all six ONLINE again. PASS.
- Stopped only the MS6 test process, clicked Refresh status and verified one OFFLINE row. PASS.
- Started shared FastAPI with the existing isolated Python environment using python -m uvicorn app:app --host 127.0.0.1 --port 18000. GET /health returned 200 with modelLoaded false and phase INITIALIZATION_ONLY. PASS. Installing dependencies into a brand-new Python environment was NOT TESTED.
- No model inference, MS6-to-Python screening call or business journey was executed. Those remain PROPOSED. The retired weather demonstration is preserved in historical Git branches.

## Artifacts and source checks

- Rendered fourteen Mermaid sources in headless Edge and parsed fourteen matching SVG roots. Reviewed full class diagrams and the architecture, REST, RabbitMQ, workflow and Python views. Diagram 14 is an abbreviated MS4 slide overview; diagram 05 is the full UML.
- Exported nineteen PowerPoint slides with timed speaker notes. Package integrity, declared 1280 by 720 geometry, heading fit, font policy and first-party import validation passed. Slides were rendered for visual review. PowerPoint desktop itself was NOT TESTED.
- Generated the editable LaTeX report and PDF from the same technical report content. LaTeX compilation PASS: downloaded a portable Tectonic 0.17.0 into the private work folder and ran tectonic --outdir work/migration/latex-build --keep-logs Documentation/Technical-Document/Validation-1.tex. It produced an eleven-page PDF with nonfatal underfull line-spacing warnings and no missing glyph warnings. The distributed eight-page PDF uses ReportLab with the same report content and a separate layout. Final distributed PDF pages were rendered and reviewed.
- Original supplied references were copied byte for byte and SHA-256 checked against their Downloads sources. The module sheet was not located. Professor PDFs and the AWD source deck were read for the audit.
- Current architecture files, Java packages, application names, contract ownership and Angular labels were searched for obsolete domain names. Historical naming remains only in explicit recovery/workflow notes and immutable references. Search findings are in MIGRATION-REPORT.md.
- Markdown file-link targets and diagram references, generated-artifact exclusions, secret patterns and staged deletions are checked before the migration commit. Results are recorded in the final audit appendix.

## Not verified

No business entity/API, data store, Gateway, Eureka, Config Server, OpenFeign integration, Keycloak authorization, RabbitMQ consumer/publisher, Docker environment, pretrained model, field-photo gate, public GitHub visibility, teacher collaboration, current issues/board, oral performance, six personal contributions or Blackboard receipt is verified by these tests.

The technical report and slides are design-review material. Relevant uncertainties and proposed corrections remain in REFERENCE-DECISIONS.md.

## Final static audit

PASS for local Markdown file targets, twelve original-source hashes in the working tree and index, current-domain naming, nineteen slide/note pairs, excluded build/dependency artifacts and the focused credential-signature scan. git diff --cached --check passed after preserving original reference line endings with Git attributes. Staged removals were reviewed against replacements. External vendor URLs inside immutable references were not revalidated during this repository migration.

Detailed before/after paths, intentional retirements and search exceptions are recorded in MIGRATION-REPORT.md. Current commands are listed in DEMO.md. The local migration commit is identified by git log -1 on the migration branch; the final handoff records its hash.

## Final design audit verification

The retained executable baseline is 914d670. Follow-up documentation commit 472f655 records acceptance and scope. This audit rerenders the fourteen Mermaid diagrams, renders the new PlantUML global use case source, checks the six class models against source dictionaries/relationships, reviews the official PDFs and deck, and checks all current diagram/contract/document names. MS3 multiplicity and draft MS1/MS5 response-code clarifications are documentation changes. Executable source/configuration content is compared with 914d670 before handoff; the earlier runtime test results remain historical evidence, without a claim that the apps were restarted in this documentation audit.

Follow-up results PASS for fourteen Mermaid renders and one PlantUML/SVG global use case render, matching source/export presence, all six class-field/relationship reviews, local Markdown links, twelve original-source hashes, obsolete current-domain names and the focused credential scan. PowerPoint package/layout/font/import validation passed for nineteen slides; the MS3 image and overview notes were updated. The eight-page PDF was regenerated and visually reviewed, and editable LaTeX compilation passed. git diff 914d670 -- Backend Frontend Infrastructure returned no differences. Runtime tests were not repeated because executable files are unchanged.

The relationship clarification adds nine dependency arrows across MS2, MS5 and MS6. EnvironmentContext and SupplyStatus are diagram-only response DTOs for existing proposed endpoints. Original class bodies, attributes, solid associations and multiplicities were compared with 622722a and preserved. SVGs and three presentation figures were regenerated and reviewed; presentation text/notes are unchanged. Diagram rendering, report generation, LaTeX compilation, Markdown links and unchanged application-code checks passed.


## Eureka addition verified 18 November 2026

This follow-up supersedes the earlier no-Eureka verification statement for the local migration checkout only. The user requested Eureka dependencies and service integration. Spring Boot 4.0.9 and Java 21 are retained; Spring Cloud BOM 2025.1.4 manages the six Eureka clients and new Infrastructure/eureka-server project. Existing application names, ports 8081-8086 and hello controllers are unchanged. Existing health tests disable Eureka to retain independent test execution.

- Seven Maven clean verify builds PASS, with six existing application tests passing (zero failures/errors). The first MS3 build failed with a missing transitive Apache HTTP client class during initial dependency resolution. A clean rerun after downloads completed passed without a dependency/code workaround. The original failed log and successful rerun are retained privately.
- Eureka server startup and dashboard HTTP 200 PASS.
- All six applications appeared in GET /eureka/apps with status UP, using their configured service names.
- All six exact Hello from MS1 through Hello from MS6 responses PASS after registration, and all six actuator health responses were UP.
- Integration tests used registry port 18761, services 18081-18086 and EUREKA_SERVER_URL as process-only overrides. Checked-in configuration remains registry 8761 and services 8081-8086. These isolated test processes were stopped afterward.
- Angular was not changed or rebuilt for this dependency-only change. Gateway routing, discovery-based inter-service calls, authentication, databases and business functionality were not added or verified by this check.

Commands and startup order are in Infrastructure/eureka-server/README.md. These changes are local and uncommitted; no module branch, main or remote was updated. Earlier tests and design-approval notes remain historical evidence.


## Java 17 baseline verified 18 November 2026

The user requested Java 17. All six service Maven projects and Infrastructure/eureka-server now set java.version to 17. Spring Boot 4.0.9 and Spring Cloud 2025.1.4 are unchanged. The earlier Java 21 statements describe prior verification; the current application baseline is Java 17.

- Built all seven projects with clean verify using the installed C:/Program Files/Java/jdk-17 (17.0.12) and Maven 3.9.11: PASS. All six existing application tests pass.
- Verified all seven application main classes have Java class-file major version 61 (Java 17): PASS.
- Started the registry and all six clients with that same Java 17 executable: PASS. Registry dashboard returned HTTP 200 and all six registrations showed UP.
- All six hello responses and all six actuator health checks: PASS. Test-only registry port 18761 and service ports 18081-18086 left configured demo ports unchanged. Test processes were stopped afterward.
- Updated the root, six service and registry run instructions to Java 17. Angular, Python, hello controllers and business design are unchanged. No commit or push was made.

VS Code's Oracle Java extension has a separate language-server runtime requirement (Java 21 or newer in the user's error log). Building the project for Java 17 does not lower that extension requirement or change global VS Code/Windows settings.
