# Session 4 defense guide

Use the adopted architecture in the technical report. The slides were prepared externally and are unchanged by this update. Reconcile this rehearsal guide with that final deck. Use the local migration branch only for the initialized application demo. Each student must use their own words and own contribution evidence. The script is a rehearsal aid, not evidence of oral readiness.

## Ten minute running order

| Time | Speaker | Content |
| --- | --- | --- |
| 0:00–0:30 | Yesmine Fattoum | Topic and farmer problem |
| 0:30–1:00 | Ghada Khadhraoui | Farmer workflow and scope |
| 1:00–2:00 | Noor Al Yaqeen Babay | Overall architecture and databases |
| 2:00–3:00 | Yesmine Fattoum | MS1 design and contracts |
| 3:00–4:00 | Ghada Khadhraoui | MS2 design and contracts |
| 4:00–5:00 | Noor Al Yaqeen Babay | MS3 design and contracts |
| 5:00–6:00 | Omar Hlal | MS4 design and contracts |
| 6:00–7:00 | Emna Dridi | MS5 design and contracts |
| 7:00–8:00 | Firas Hassine | MS6 design and contracts |
| 8:00–8:30 | Omar Hlal | REST versus RabbitMQ |
| 8:30–9:00 | Emna Dridi | Shared Python proposal and limits |
| 9:00–9:30 | Firas Hassine | Git evidence, schedule and risks |
| 9:30–10:00 | Yesmine Fattoum | Live hello check and approval questions |

The individual diagram and contract slides share each student's sixty-second slot. Leave ten minutes after the talk for questions. The required-deliverables sheet allows ten to fifteen minutes, while the rubric agenda targets ten; rehearse ten.

## Individual explanations

### MS1 Farm & Plot Management

My service owns farm and plot register with one owner from JWT; no password handling. The proposed database is farm_db, isolated so that my service controls its rules and transactions. MS2–MS6 request plot or farm facts and owner checks. No outgoing business calls. No events; owner checks need an immediate reply. Callers fail closed when ownership cannot be checked. The current implementation is a Spring Boot startup skeleton and GET /hello. The class diagram and business APIs are proposed.

### MS2 Agro-Environment

My service owns weather and historical climate context, private declared soil and provenance. The proposed database is environment_db, isolated so that my service controls its rules and transactions. MS3 requests soil/climate; MS4 requests ET0; MS6 may request past context. MS1 owner check and external Open-Meteo. No events; required context is read synchronously. MS1 down blocks private soil; provider outage permits only bounded-age labeled cache. The current implementation is a Spring Boot startup skeleton and GET /hello. The class diagram and business APIs are proposed.

### MS3 Crop Suitability & Seasons

My service owns explainable crop checks and planting selection, with daily Kc from versioned references. The proposed database is crop_db, isolated so that my service controls its rules and transactions. MS4 requests planting IDs and daily Kc. MS1 owner/plot check and MS2 environment. No events; MS4 needs Kc before calculation. MS1 down gives 503; missing MS2 context yields UNKNOWN checks. The current implementation is a Spring Boot startup skeleton and GET /hello. The class diagram and business APIs are proposed.

### MS4 Water Demand Estimates

My service owns reference crop-water demand using ETc, area and optional efficiency. The proposed database is water_estimate_db, isolated so that my service controls its rules and transactions. MS5 requests seasonal estimates; the frontend requests saved week plans. MS1 area/efficiency, MS2 ET0 and MS3 Kc. Publishes WaterPlanCreated and WaterPlanRevised with daily values to MS5/MS6. Missing input gives 422; dependency down gives 503 and no finalized estimate. The current implementation is a Spring Boot startup skeleton and GET /hello. The class diagram and business APIs are proposed.

### MS5 Seasonal Water Budget & Supply

My service owns declared water sources and deliveries, historical seasonal scenarios and conditional storage projection. The proposed database is supply_db, isolated so that my service controls its rules and transactions. Frontend reads supply status and scenarios. MS1 farm owner check and MS4 seasonal values. Consumes plan events and IrrigationRecorded; publishes no event. Owner dependency down gives 503; missing scenario stays explicitly unavailable. The current implementation is a Spring Boot startup skeleton and GET /hello. The class diagram and business APIs are proposed.

### MS6 Irrigation Journal & Analytics

My service owns declared irrigation journal, plan-versus-record differences and optional leaf-screening metadata. The proposed database is journal_db, isolated so that my service controls its rules and transactions. Frontend creates and reads records, analytics and optional screening. MS1 plot owner check, optional MS2 context and proposed Python inference. Consumes plan events and publishes IrrigationRecorded to MS5. MS1 down blocks writes; Python down affects only screening; weather context is optional. The current implementation is a Spring Boot startup skeleton and GET /hello. The class diagram and business APIs are proposed.

## Questions everyone must answer

- Why six services? Each owns one business capability and its private data, with MS4 owning all crop-water-demand equations.
- Gateway versus Eureka? Gateway routes browser requests. Eureka supplies service addresses. Config Server supplies settings. Keycloak issues tokens.
- Why REST? Ownership, area, ET0 and Kc are needed before an operation can finish. Unavailable required data blocks a new result.
- Why RabbitMQ? A saved plan or record can update several independent read models later. Consumers use unique event IDs and revision checks.
- Is delivery exactly once? No. Acknowledge after local commit, ignore duplicate IDs, handle older plan revisions, and define publish retry identity.
- Are private plot IDs sufficient for authorization? No. Read the owner from a validated JWT and ask MS1 about ownership.
- Are low/typical/high future weather predictions? They are scenarios from historical data, with a source and year range.
- Does a lower declared irrigation total prove savings? It only shows a difference from an estimate. It does not establish agronomic adequacy or cause.
- Is the leaf result a diagnosis? It is a possible class from an approved fixed pretrained model, with uncertainty and known limitations. No model has been selected or tested yet.
- What actually works? Consult VERIFICATION.md. Hello, health and status integration are initialization evidence. Business APIs and infrastructure remain proposed.

## Example arithmetic to explain

Teaching example only. ET0 6 mm, Kc 1.15 and area 5000 m2 produce ETc 6.9 mm and cropUseM3 34.5. With declared efficiency 0.90, grossM3 is 38.333... . Seven identical days total 268.333... m3 before display rounding. Rain is shown, not subtracted. The estimate has no soil water balance and cannot prescribe pumping time.

A declared irrigation of 120 minutes at 5 L/s gives 36 m3. Duration alone gives null and UNKNOWN. MS5 uses recorded use in place of planned use for a day, so it must never subtract both. A user without storage gets delivery timing and context, with no depletion date.

## Demo recovery

Run a service from the migration branch and open its exact /hello path without a trailing slash. A 404 can indicate an older checkout or a running stale process. A port-in-use failure means a previous server is listening; inspect it before stopping it. Never kill every Java process. The Angular page needs all six services for six ONLINE rows.

## Before entering the room

Confirmed module owners are Yesmine Fattoum (MS1), Ghada Khadhraoui (MS2), Noor Al Yaqeen Babay (MS3), Omar Hlal (MS4), Emna Dridi (MS5), Firas Hassine (MS6). Shared responsibilities still need confirmation. Badi3a is the professor. Review D01-D19. Open the technical PDF, slides, architecture SVG, individual class SVGs, contracts and Git history. The user confirms GitHub setup completed and the screenshot shows professor badi3a as a collaborator. Keep that evidence available and confirm the Blackboard receipt. Do not claim approval, personal contribution or integration work without evidence.

## Final design audit additions

Open [global UML use cases](Diagrams/15-global-use-cases.svg) when explaining the farmer actor and overall scope. Use it within the existing shared overview slot; the running order remains ten minutes. The MS3 diagram now specifies exactly three checks. The [design decisions](REFERENCE-DECISIONS.md) distinguishes valid relationships from unresolved keys and method-level design decisions. Do not describe the absent domain method signatures as implemented behavior.

## Files to open

- Technical-Document/Validation-1.pdf for the adopted architecture and detailed design.
- The final external presentation, after exporting it to Documentation/Presentation.
- Diagrams/15-global-use-cases.svg, each owner's class SVG, and API-Contracts/README.md.
- Diagrams/08-synchronous.svg and Diagrams/09-asynchronous.svg for REST and RabbitMQ.
- The live GitHub board, issues and personal commits, followed by the tested local hello endpoints if requested.

The supplied global PNG remains unchanged. Explain that its MS2-MS5 labels, MS6 database and some arrows differ from the adopted report overview. Do not silently present two conflicting diagrams as the same architecture.

## Questions for Badi3a

Confirm the six-student adaptation, stateless shared Python versus an advanced shared database, and expected workshop versions. Ask whether conceptual classes plus API operations are sufficient or whether domain method signatures are expected. These are design approval questions; do not implement new features during Validation 1.
