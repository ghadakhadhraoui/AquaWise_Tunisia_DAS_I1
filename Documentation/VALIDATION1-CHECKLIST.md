# Validation 1 official requirements audit

Audit date 17 November 2026. Sources are the unchanged professor PDFs and AWD deck in References. PASS means the inspected evidence satisfies the documentary or initialization item. PARTIAL means evidence exists with a stated gap. FAIL means a required deliverable has no sufficient evidence. NOT VERIFIED means a live, external or personal outcome could not be established. No grade is predicted.

## Team criteria

| Criterion | Status | Evidence | Remaining gap |
| --- | --- | --- | --- |
| E1 Topic and functional analysis, 2 points | PASS | Technical-Document/Validation-1.md topic, actors and scope; Diagrams/15-global-use-cases.svg and Diagrams/10-farmer-workflow.svg | Professor reviews scope |
| E2 Microservice breakdown, 2 points | PARTIAL | Six handbooks, six class models, README service table | Six-student/shared advanced-service interpretation requires confirmation |
| E3 Data and communications, 2 points | PARTIAL | DATA-MODEL.md; API-Contracts; Diagrams/08, 09, 13 | MySQL isolation proposal needs acceptance; revision/profile and UNKNOWN cases D07–D14 need agreement |
| E4 Technical architecture, 2 points | PARTIAL | Diagrams/01-architecture.svg and Infrastructure/README.md cover frontend, Gateway, Eureka, Config, Keycloak, stores, Docker, RabbitMQ | Required shared advanced database/stateless Python interpretation and future workshop versions unresolved; runtime infrastructure is later work |
| E5 Git repository and documentation, 2 points | PARTIAL | Required directories, six initialized projects, README, LaTeX report, slides and preserved history | Public access returns 404 unauthenticated; teacher permissions, board, real names and six personal contributors not verified; migration is local |
| E6 Oral presentation, 2 points | PARTIAL | Nineteen slides with timed notes and SESSION4_DEFENSE_GUIDE.md; ten-minute plan | Actual rehearsal, balanced delivery and attendance NOT VERIFIED |

## Individual criteria for each service

Each I1 is worth 3 points, I2 2 points, I3 1 point and I4 2 points. Naming a slot is not assigning a real student. Each owner must personally present their own module; the rubric gives zero on I1–I3 if that does not happen.

| Module / criterion | Status | Evidence | Remaining gap |
| --- | --- | --- | --- |
| MS1 I1 design | PARTIAL | Diagrams/02-farm-plot-service.svg; API-Contracts/farm-plot-service.md; proposed database farm_db | Resolve relevant key/status/optional-scope decisions in REFERENCE-DECISIONS.md |
| MS1 I2 interactions | PASS | API-Contracts/farm-plot-service.md; shared REST graph, error behavior and event contracts | Owner must explain immediate dependency and failure behavior |
| MS1 I3 initialization and contribution | PARTIAL | Backend/farm-plot-service; clean verify and startup HTTP PASS | Named owner and genuine personal contribution evidence missing |
| MS1 I4 oral answers | NOT VERIFIED | Defense guide and one-minute slot prepared | Test the student's independent answers live |
| MS2 I1 design | PARTIAL | Diagrams/03-agro-environment-service.svg; API-Contracts/agro-environment-service.md; proposed database environment_db | Resolve relevant key/status/optional-scope decisions in REFERENCE-DECISIONS.md |
| MS2 I2 interactions | PASS | API-Contracts/agro-environment-service.md; shared REST graph, error behavior and event contracts | Owner must explain immediate dependency and failure behavior |
| MS2 I3 initialization and contribution | PARTIAL | Backend/agro-environment-service; clean verify and startup HTTP PASS | Named owner and genuine personal contribution evidence missing |
| MS2 I4 oral answers | NOT VERIFIED | Defense guide and one-minute slot prepared | Test the student's independent answers live |
| MS3 I1 design | PARTIAL | Diagrams/04-crop-suitability-service.svg; API-Contracts/crop-suitability-service.md; proposed database crop_db | Resolve relevant key/status/optional-scope decisions in REFERENCE-DECISIONS.md |
| MS3 I2 interactions | PASS | API-Contracts/crop-suitability-service.md; shared REST graph, error behavior and event contracts | Owner must explain immediate dependency and failure behavior |
| MS3 I3 initialization and contribution | PARTIAL | Backend/crop-suitability-service; clean verify and startup HTTP PASS | Named owner and genuine personal contribution evidence missing |
| MS3 I4 oral answers | NOT VERIFIED | Defense guide and one-minute slot prepared | Test the student's independent answers live |
| MS4 I1 design | PARTIAL | Diagrams/05-water-demand-service.svg; API-Contracts/water-demand-service.md; proposed database water_estimate_db | Resolve relevant key/status/optional-scope decisions in REFERENCE-DECISIONS.md |
| MS4 I2 interactions | PARTIAL | API-Contracts/water-demand-service.md; shared REST graph, error behavior and event contracts | Freeze revision, publish identity, unavailable-scenario and Python security details |
| MS4 I3 initialization and contribution | PARTIAL | Backend/water-demand-service; clean verify and startup HTTP PASS | Named owner and genuine personal contribution evidence missing |
| MS4 I4 oral answers | NOT VERIFIED | Defense guide and one-minute slot prepared | Test the student's independent answers live |
| MS5 I1 design | PARTIAL | Diagrams/06-water-budget-service.svg; API-Contracts/water-budget-service.md; proposed database supply_db | Resolve relevant key/status/optional-scope decisions in REFERENCE-DECISIONS.md |
| MS5 I2 interactions | PARTIAL | API-Contracts/water-budget-service.md; shared REST graph, error behavior and event contracts | Freeze revision, publish identity, unavailable-scenario and Python security details |
| MS5 I3 initialization and contribution | PARTIAL | Backend/water-budget-service; clean verify and startup HTTP PASS | Named owner and genuine personal contribution evidence missing |
| MS5 I4 oral answers | NOT VERIFIED | Defense guide and one-minute slot prepared | Test the student's independent answers live |
| MS6 I1 design | PARTIAL | Diagrams/07-irrigation-journal-service.svg; API-Contracts/irrigation-journal-service.md; proposed database journal_db | Resolve relevant key/status/optional-scope decisions in REFERENCE-DECISIONS.md |
| MS6 I2 interactions | PARTIAL | API-Contracts/irrigation-journal-service.md; shared REST graph, error behavior and event contracts | Freeze revision, publish identity, unavailable-scenario and Python security details |
| MS6 I3 initialization and contribution | PARTIAL | Backend/irrigation-journal-service; clean verify and startup HTTP PASS | Named owner and genuine personal contribution evidence missing |
| MS6 I4 oral answers | NOT VERIFIED | Defense guide and one-minute slot prepared | Test the student's independent answers live |

## Deliverable and submission checks

| Official item | Status | Evidence or action |
| --- | --- | --- |
| Backend, Frontend, Documentation/Presentation, Documentation/Diagrams, README | PASS | Present in migrated tree |
| One initialized project per student service | PASS | Six Maven builds and startup/hello/health checks passed |
| Technical document in Word or LaTeX | PASS | Technical-Document/Validation-1.tex and accompanying architecture.png; PDF generated from the same content |
| Technical document covers all slide material in greater detail | PASS | Topic, use case, six data models, APIs/statuses, interactions, stack, ownership, planning, risks and submission are covered |
| Editable technical source compiles through its own typesetting tool | PASS | Tectonic 0.17.0 compiled Validation-1.tex to an eleven-page PDF, with no missing glyph warnings. The distributed eight-page report PDF uses the same content with a separate ReportLab layout |
| Architecture and main diagrams | PASS | Fourteen Mermaid/SVG pairs and one PlantUML/SVG global use case pair, including six full class models |
| Individual API contracts and event examples | PARTIAL | Complete handbook-derived drafts; identified corrections require team acceptance |
| Public repository accessible to professor | NOT VERIFIED | Connector metadata 404, search 422 and unauthenticated REST API 404; Git fetch succeeds |
| Teacher added as collaborator | NOT VERIFIED | Professor handle and permissions not available |
| Six student names, assignments and personal commits | PARTIAL | Six slots; author history has two identities associated with repository owner |
| Project management tool | NOT VERIFIED | Historical issue links exist; current issue state and board URL have not been established |
| Each owner presents their own module in at most one minute | NOT VERIFIED | Timed notes allocate 20 seconds diagram plus 40 seconds API; rehearsal pending |
| Shared service presented by one member and owned by whole team | PARTIAL | Shared Python design slide assigned to Student 5; real owner/reviewer and professor scope acceptance pending |
| Ten-to-fifteen-minute presentation and ten-minute discussion | PARTIAL | Ten-minute plan meets both timing documents; live delivery not verified |
| Blackboard repository link, project name and team members | NOT VERIFIED | One named submitter must complete submission |
| Blackboard technical report, presentation and overall diagram | NOT VERIFIED | Files prepared; publication and receipt pending |
| Design validation before business development | NOT VERIFIED | No new business features implemented; professor approval and hello permission not recorded |

The official grid is 12 team points and 8 individual points. A weighted completion percentage would imply oral and personal evidence that this audit cannot establish, so none is assigned. The artifacts support a design review WITH RESERVATIONS. The project should not be described as fully validated or fully implemented.

## Priority actions before submission

1. Professor confirms D01–D03 and D19, especially shared Python/database requirements. Allow a short review meeting; response time is external.
2. Team assigns six real names and shared owners, records authentic review/contributions and supplies the board URL. Estimate 30–60 minutes for allocation and initial reviews, with genuine contributions requiring each student.
3. Resolve high-risk contract decisions D07–D14 and approve additions from shared rules. Estimate one 45–60 minute team contract review.
4. Review this migration and authorize publishing its branch. Verify public access and teacher collaborator rights. Estimate 10–15 minutes once account access is available.
5. Rehearse the ten-minute talk and ten-minute question round, then have one named member submit the Blackboard package and record the receipt. Estimate 30–40 minutes plus any portal delay.

Business persistence, providers, crop/Kc rules, estimates, budgets, journal logic, real inference, Gateway, OpenFeign, RabbitMQ, Keycloak and Docker belong to the approved later implementation plan. They are not required to be complete for this design validation.

## Follow-up audit

The full migration is retained by user decision. [Final design audit](FINAL-DESIGN-AUDIT.md) records the six model checks, corrected MS3 multiplicity, global UML use cases and draft status-code clarifications. A missing verified board URL is reported as NOT VERIFIED rather than proof that no board exists. Professor approval and external submission checks remain pending.
