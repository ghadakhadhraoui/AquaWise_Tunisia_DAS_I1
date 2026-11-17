# Final Validation 1 design audit

Audit date 17 November 2026. The user has explicitly accepted migration commit 914d670 and cancelled restoration. The two pending convention/migration-plan files were committed as 472f655. This follow-up audit changes design artifacts and documentation only. Java, Python, Angular and executable configuration remain byte-identical to 914d670.

Overall readiness is WITH RESERVATIONS. Design artifacts are present and use the adopted six-service architecture. Source-level implementation, initialization verification, proposed business design and professor approval are separate evidence categories. The official grid is 12 team points and 8 individual points. No live oral score or invented completion percentage is assigned.

## Official references and scope

Reviewed the repository copies of AWD_Required_Deliverables.pdf, Validation1_Evaluation_Grid.pdf and Presentation_MiniProject_AWD_2026_2027_EN.pptx. The nine team references remain unchanged and hash-verified. The module sheet cited inside the handbooks was not located and is not independently verified.

The official rubric expects initialized projects and design at Session 4, with business development after approval. It calls for conceptual models and planned REST contracts, with database ownership and justified communications. It does not explicitly require operation signatures, getters or setters in each domain class. The official four-student/shared-advanced-database example still needs interpretation for this six-student team and the stateless Python proposal.

## Six class diagrams

The classes and fields were checked against chapter 6 of each source handbook, plus its API, rule and event sections. All attribute fields and local relationships remain proposed. UUID references to other services have no cross-database UML association. There is no inheritance requirement supported by the references. No class methods are currently specified. API operations are documented separately; method signatures and their placement remain a pre-implementation design decision if the professor requests them.

| Module | Classes / attributes / methods | Relationship and boundary findings | Design status |
| --- | --- | --- | --- |
| MS1 Farm & Plot Management | 2 / 18 / 0 | Farm and Plot match the handbook. Farm 1 to Plot 0..* permits an empty newly created farm. Each plot has one farm. ownerSub is a String on Farm; soil/crop values remain with other services. | PASS conceptual model; operation-level expectation to confirm |
| MS2 Agro-Environment | 5 / 38 / 0 | WeatherSnapshot, ClimateHistoricalSummary, SoilObservation and optional SoilMapEstimate match ownership. EnvironmentContext now shows the documented response dependencies on these inputs. Climate/soil-map identity keys remain unresolved in D08. | PARTIAL identifier keys |
| MS3 Crop Suitability & Seasons | 4 / 41 / 0 | CropProfile links 1 to 0..* assessments and plantings. Assessment composes exactly 3 CheckResult values, corrected from 1..*. These are embedded values. Profile code/version identity and historical retention remain unresolved in D09. | PARTIAL profile version identity |
| MS4 Water Demand Estimates | 3 / 40 / 0 | WeekEstimate composes 1..7 DailyEstimate rows for a revision. SeasonalEstimate remains separate. Inputs, provenance, units and nullable grossM3 are retained. Stable planId/revision identity and monthly seasonal storage remain D07/D14. | PARTIAL revision/monthly keys |
| MS5 Seasonal Water Budget & Supply | 8 / 43 / 0 | WaterSource 1 to 0..* Delivery and StorageReading is consistent. Farm IDs are external. PlanDayCopy, RecordedUseCopy and ProcessedEvent are independent local projections/idempotency data. ScenarioMonthList is an embedded structure, not an invented business entity. SupplyStatus now shows the existing response calculation dependencies. Copy keys and overlap ordering remain D11/D14. | PARTIAL projection/scenario identity |
| MS6 Irrigation Journal & Analytics | 5 / 38 / 0 | IrrigationRecord, PlanDayCopy, ProcessedEvent and optional LeafCheck match the source. DayComparison is a calculated DTO with explicit dependencies on PlanDayCopy and IrrigationRecord. No artificial database association is inferred from shared external IDs. ownerSub is String per shared rules, correcting the source table UUID grouping. D11–D13 cover ordering, correction and unknown/basis semantics. | PARTIAL journal/comparison semantics |

Decimal fields stand for proposed BigDecimal values. Suffixes optional and unique are diagram annotations rather than JSON field-name changes. Enumerations and collection names refer to the supplied dictionaries. Farm/plot location fallback, one source per farm and one active planting per plot are business constraints in the contracts, not additional cross-service UML relationships.

No existing class, attribute or method was removed. The audit corrected the MS3 composition multiplicity. The subsequent relationship clarification adds response DTOs and the missing calculation dependencies documented below. No new business entity or method was invented. The corrected class figure is synchronized with the presentation. Full SVG files should be opened for attribute inspection; diagram 14's selected-field MS4 overview is explicitly abbreviated.

## Global UML use cases

Diagrams/15-global-use-cases.puml is the single complete global UML use case source, with a matching rendered SVG. The older 10-farmer-workflow is an activity/workflow diagram and complements it. The system boundary contains all six modules and shared Python. Farmer is the primary single-owner actor. Keycloak and Open-Meteo are supporting external actors. The diagram expresses user goals, rather than treating databases or service-to-service REST links as user actors.

| Workflow | Owning module | Contract coverage |
| --- | --- | --- |
| Sign in | Keycloak platform | Proposed authentication; MS1 stores no passwords |
| Register/read farm, add/read plot, declare irrigation setup | MS1 Farm & Plot Management | Farms, plots and irrigation-setup paths |
| Read weather/history and declare/read private soil | MS2 Agro-Environment | Environment/soil and historical-climate paths |
| Assess crop options and confirm/read planting | MS3 Crop Suitability & Seasons | Crop-assessments, crops and plantings |
| Request/read 1–7 day demand; calculate seasonal demand for budgets | MS4 Water Demand Estimates | Week estimate paths and internal season endpoint |
| Declare sources/deliveries, confirm receipt, record storage, inspect supply and scenarios | MS5 Seasonal Water Budget & Supply | Source, delivery, storage, supply-status and seasonal-budget paths |
| Record/read irrigation and compare against plans | MS6 Irrigation Journal & Analytics | Journal and analytics paths |
| Optional leaf screening with uncertainty/limitations | MS6 plus shared Python | Proposed leaf-checks and internal predict-leaf paths |

The storage projection extends supply-status viewing under the stated storage/input condition. Seasonal budget includes MS4 seasonal demand. Screening includes internal model classification when the optional feature is approved. Authentication and ownership checks are private-use-case preconditions. No new actor role, pump automation, diagnosis or agronomic feature is introduced.

## Consistency findings and corrections

The six module names agree across full class diagrams, overall architecture, REST graph, use cases, contract headings, technical report, presentation titles, README and current backend folder mapping. Compact diagrams may abbreviate a label; their mapping to the complete names is documented. Recovery notes and immutable source documents legitimately retain historical branch names and original author context.

MS4 alone owns ETc/crop demand. MS3 supplies Kc and profiles. MS5 and MS6 convert declared duration/flow for their own delivery/journal purposes. Plan events originate at MS4, with MS5/MS6 consumers. IrrigationRecorded originates at MS6 and is consumed by MS5. Java ownership calls forward the validated user JWT. Proposed Python receives image and cropCode after MS6 ownership checks. The synchronous graph has no circular dependency.

Two clear status-code omissions were corrected in draft contracts and the technical report: MS1 plot creation includes 409 from its own area-exceeds-farm rule; MS5 seasonal-budget errors include 503 for an unavailable required owner check. Sources remain unchanged. The MS4-outage unavailable-scenario payload remains explicitly unresolved. Historical scenarios remain distinct from forecasts; records are declared or estimated; unknown values remain null; diagnosis, savings and root-cause claims are excluded.

## Deliverable readiness

| Deliverable | Status | Remaining action |
| --- | --- | --- |
| Project idea, actor and scope | PASS documented | Professor reviews scope |
| Six full class UML diagrams | PARTIAL design freeze | Models present; resolve keys/versions and confirm method-level expectation |
| Complete global UML use case diagram | PASS documented/rendered | Review with six owners |
| Global technical architecture | PARTIAL approval | Confirm shared Python/database interpretation and version policy |
| REST, RabbitMQ, workflow and Python diagrams | PASS documented/rendered | Agree unresolved payload/ordering details |
| Six API contracts and events | PARTIAL contract freeze | D07–D14, source additions and unavailable-scenario schema |
| Technical report Markdown, editable LaTeX and PDF | PASS local artifact | Review named team details and professor decisions |
| Presentation and defense guide | PARTIAL delivery | Nineteen slides, notes and ten-minute plan exist; rehearse with actual owners |
| README, conventions and repository organization | PASS local structure | Approve publication after review |
| Existing six apps, Angular and Python health | PASS prior initialization verification | Prior tests remain evidence; no executable files changed in this audit |
| Real names, allocation and shared owners | PARTIAL | Assign six names/handles, Python lead/reviewer and submitter |
| Six personal Git contributions | NOT VERIFIED | Each student supplies authentic contribution evidence |
| Issues/project management board | NOT VERIFIED | Verify existing issue contents/assignees and provide actual board URL |
| Public Git access and teacher collaboration | NOT VERIFIED | Last unauthenticated request returned 404; check account/access manually |
| Blackboard submission | NOT VERIFIED | One named student submits the complete package and retains receipt |

## Official grading criteria

| Criterion | Status | Evidence and remaining issue |
| --- | --- | --- |
| E1 topic/functional analysis | PASS documented | Report and global use cases cover problem, farmer and scope |
| E2 decomposition | PARTIAL approval | Six clear business boundaries; advanced shared-service interpretation open |
| E3 data/communications | PARTIAL design freeze | Private databases, REST/events and failures documented; keys/revisions/unknown semantics open |
| E4 technical architecture | PARTIAL approval | Mandatory platform components drawn; shared database and workshop-version decisions open |
| E5 Git/documentation | PARTIAL external evidence | Required structure and files exist; public access, teacher, real contributors and board pending |
| E6 oral presentation | PARTIAL preparation | Deck/notes/timing plan present; delivery/attendance not verified |
| I1 each student's model/API | PARTIAL | Six models/contracts exist; named owners must freeze and defend their decisions |
| I2 each student's interactions | PARTIAL overall | Immediate REST and later events justified; owner must explain failures and open contract cases |
| I3 initialized project/personal Git | PARTIAL | Six builds/startups previously passed; six genuine personal contributions remain unverified |
| I4 independent answers | NOT VERIFIED | Must be assessed with actual students |

See VALIDATION1-CHECKLIST.md for each student's I1–I4 row. Business functionality, deployed infrastructure and inference are later work following design approval; their absence is not a missing Session 4 implementation requirement.

## Remaining decisions and actions

Professor confirmation is required for the six-student/shared FastAPI and advanced-database interpretation, six isolated MySQL databases on one instance, workshop-compatible versions and initialization permission. Ask whether conceptual attribute diagrams are sufficient or operation signatures are expected. Acceptance of commit 914d670 by the user is not professor approval.

The team must resolve D07–D14 before implementation: plan/revision/copy keys, crop-profile history, overlapping-plan ordering, stable retry event IDs, monthly storage, correction semantics, incomplete volumes, zero-plan percentages and gross-versus-crop-use comparison basis. Freeze shared-rule additions and optional-feature limits. Assign named owners and make genuine contributions. Provide the board and instructor access details. Rehearse ten minutes with each owner at most one minute, followed by the ten-minute question round. The submission checklist uses the union of both professor files.

Publishing is pending explicit user approval. This audit does not authorize a push, merge, visibility change or Blackboard submission.

## Response and calculation connections

Solid relationships retain the existing entity associations, compositions and multiplicities. Dashed arrows are UML dependencies. EnvironmentContext is a response DTO for the already proposed environment endpoint; it assembles weather, historical climate, private soil and optional map data. SupplyStatus is the calculated response already described by the supply-status contract; it uses source, deliveries, storage readings, daily plans and recorded-use copies. DayComparison uses plan-day copies and irrigation records for the same plot/day.

The two response-class names make those existing contract representations explicit in UML. They add no persistent entity, endpoint or executable class. Only their existing plotId/farmId identifiers are shown; response content is represented through the dependency arrows and documented contracts. Dashed dependencies carry no ownership multiplicity. ProcessedEvent remains a separate technical idempotency ledger. ScenarioBudget and optional LeafCheck retain their separate purposes. There is no documented association to invent between these records and unrelated entities.
