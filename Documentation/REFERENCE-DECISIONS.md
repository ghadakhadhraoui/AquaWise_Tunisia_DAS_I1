# Reference reconciliation and decisions

All items below are PROPOSED corrections or NEEDS PROFESSOR CONFIRMATION. The reference handbooks have not been edited. Their source hashes are in References/MANIFEST.json.

| ID | Reference gap or inconsistency | Proposed correction or question | Owner |
| --- | --- | --- | --- |
| D01 | Official deck uses four individual services and one shared service with MongoDB/PostgreSQL. Team has six students and a stateless Python proposal. | Obtain written acceptance of six Spring Boot services plus shared FastAPI, its purpose and whether it requires an independent PostgreSQL database. | Professor and team |
| D02 | Six independent MySQL databases on one instance are proposed; deck examples include H2. | Confirm separate databases and credentials on one instance are accepted. | Professor |
| D03 | References ask for workshop versions; repository uses Boot 4.0.9 and Java 21. | Preserve the working versions for this migration. Confirm Spring Cloud and Swagger compatibility before infrastructure work. No Cloud dependency is installed. | Professor and platform lead |
| D04 | Shared rules section 3 says every REST caller forwards JWT; Python handbook forbids receiving user tokens or plot IDs. | Apply JWT forwarding to Java services. MS6 checks ownership, then sends image and cropCode only to private-network Python. Decide service identity protection before deployment. | MS6 and security lead |
| D05 | Proposal v1 event has grossM3 only and uses DEMO_DATA; shared rules add cropUseM3, plantingId and demoData boolean. | Use shared rules section 4 payloads and section 5 labels as the proposed migration contract. Accept all eight additions in its section 7 explicitly before implementation. | Team |
| D06 | MS1 API table omits 409 although its area-exceeds-farm example returns 409. | Add 409 PLOT_AREA_EXCEEDS_FARM to create-plot errors. MS1 has no endpoint for archiving despite an archived field. Keep archive mutation deferred until agreed. | MS1 |
| D07 | WeekEstimate saves revision, but handbook says a stable planId has many revisions while listing id as planId. | Decide composite key (planId, revision) for versioned plans and daily key (planId, revision, date). Publish retry must reuse a stable eventId for a saved event. No exactly-once claim. | MS4 and consumers |
| D08 | ClimateHistoricalSummary and optional SoilMapEstimate lack explicit IDs. | Confirm natural keys: coordinates/month/year range/provider for climate and plot/provider/fetch time for soil map. Do not invent UUIDs in UML. | MS2 |
| D09 | Planting pins profileVersion but CropProfile is keyed by code. | Decide a historical profile key (code, version) or an immutable snapshot before implementing Kc history. Planting-close transition has no listed endpoint. | MS3 |
| D10 | MS5 GET seasonal budget calls MS1/MS4 but its table omits 503. | Show a 200 response with explicit unavailable scenario when only MS4 is down. An unavailable required ownership check returns 503. Define the response fields before coding. | MS5 |
| D11 | Two plan IDs can overlap the same plot/date; copies lack createdAt or stable ordering across IDs. | Add planCreatedAt or a single-active-plan rule to resolve newest-plan ties. Decide before consumers are built. Same revision with conflicting content must be quarantined. | MS4, MS5, MS6 |
| D12 | MS6 says a mistake is corrected by a new record, but sums all records. | Do not call a second positive record a correction. Confirm an append-only cancellation/correction event or explicitly prohibit correction in MVP. | MS6 and MS5 |
| D13 | MS6 allows sum of known records but says unknown volume prevents comparison; plannedGross fallback to cropUseM3 changes the basis. | Mark a day incomplete if any record volume is unknown. Return comparisonBasis GROSS or CROP_USE if the fallback is accepted. Gross application and net crop use must be labeled separately. Zero plan needs a guarded percent result. | MS6 |
| D14 | SeasonalEstimate and ScenarioBudget contain monthly scenario structures without a complete storage mapping. | Diagram only the handbook entities. Confirm one-row-per-month versus embedded JSON, uniqueness and provenance before persistence implementation. | MS4 and MS5 |
| D15 | Python inference proposed as stateless; inference result metadata is optional in MS6. No model has been selected or tested. | Complete licence/class coverage checks and an independent field-photo gate before integration. No diagnosis or accuracy claim. Confirm threshold and the 5 MB limit. | Shared team |
| D16 | Security, cache age 24 h, stale storage 7 days, 30 percent and 5 m3 anomaly limits are assumptions. | Professor/team must approve these defaults and sample agronomic values. Unknown cause stays UNKNOWN. | Team |
| D17 | Required deliverables allow 10–15 min; evaluation grid agenda says 10 min. | Rehearse a 10-minute presentation with each student's own module at most 60 seconds and 10 minutes reserved for questions. | Team |
| D18 | Current branch names encode the previous architecture. | Keep existing branches intact. Review this migration locally and agree a later branch rollout, with owners and checks, before publishing module changes. | Team |
| D19 | Official rubric prohibits business development before approval; team reports hello permission. | Preserve only existing hello initialization and a truthful FastAPI process health. Ask professor to confirm initialization demo and technical migration are allowed. | Professor |

Private ownership checks fail closed. No business API or database implementation is added in this migration. The copied handbooks may include stale statements such as no repository inspected and no code run; those describe the reference author's original context. Current repository evidence is reported separately in VERIFICATION.md.

## Final audit clarifications

- MS3 CheckResult multiplicity is corrected to exactly 3, matching the existing three-check requirement. No class or attribute is removed.
- D06 draft create-plot errors now include 409. D10 draft seasonal-budget errors include 503 for failed required ownership checks. Unavailable-scenario payload details remain open.
- The MS6 handbook groups id, plotId and ownerSub as UUID types, while the shared contract defines ownerSub as JWT sub text. The diagrams correctly use String ownerSub. Source handbooks remain unchanged.
- All six class diagrams are conceptual attribute/relationship models with no operation signatures. The official I1 rubric requires responsibilities, data model, database justification and planned REST contracts; it does not explicitly demand methods in every class. Ask the professor if operation-level UML is expected. Record any requested signatures before code changes.
- The user accepted the entire migration in 914d670. Restoration is cancelled. This acceptance is a team/code decision and does not establish professor design approval.
