# MS6 Irrigation Journal & Analytics

> **Status, 30 December 2026.** The service is implemented. This page is the first design of the team, so words such as
> "proposed" or "not executed" describe that moment. The exact current API is in Swagger, and the test results are in
> [TEST-RESULTS.md](../Final/TEST-RESULTS.md).

PROPOSED business contract. Only GET /hello and GET /actuator/health are implemented. The reference handbook's statement that no endpoints exist refers to its proposed business paths.

Database ownership is journal_db (MySQL proposed). See [source handbook](../References/06_MS6_Irrigation_Journal_and_Analytics_Student_Handbook.md).

## 7. API contract

All endpoints are PROPOSED. They do not exist in a repository yet. All need a JWT.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `POST /api/v1/irrigation-records` | Save one irrigation; publish the event | Front end | 201 | 400, 401, 403, 404, 503 |
| `GET /api/v1/irrigation-records?plotId=&from=&to=` | My records | Front end | 200 | 401, 403 |
| `GET /api/v1/irrigation-analytics?plotId=&from=&to=` | Plan and record per day, with marks | Front end | 200 | 400, 401, 403 |
| `POST /api/v1/leaf-checks` | Upload a leaf photo; pass it to Python; show the answer | Front end | 201 | 400, 401, 403, 413, 415, 503 |

The `GET` list is a small addition to v1 (file 00, section 7).

`POST /api/v1/leaf-checks` also accepts `laboratory=true` for an experimental disease suggestion, and `GET /api/v1/leaf-checks?plotId=` lists the last 20 checks of a plot. See [the leaf contract](shared-leaf-screening.md).

**Exchange 1: record an irrigation** (ILLUSTRATIVE / NOT EXECUTED)

```
POST /api/v1/irrigation-records
Authorization: Bearer <Ahmed's token>

{ "plotId": "c41d0000-0000-4000-8000-000000000007",
  "date": "2027-07-05", "durationMin": 120, "flowLps": 5, "note": "" }
```

```
201 Created

{ "id": "aa010000-0000-4000-8000-000000000099",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "date": "2027-07-05", "durationMin": 120, "flowLps": 5,
  "volumeM3": 36.0, "volumeKind": "ESTIMATED",
  "volumeNote": "Computed from declared minutes and declared flow." }
```

If the body has only `"durationMin": 90`: the answer has `"volumeM3": null, "volumeKind": "UNKNOWN"`.

**Exchange 2: analytics** (ILLUSTRATIVE / NOT EXECUTED)

```
GET /api/v1/irrigation-analytics?plotId=c41d0000-0000-4000-8000-000000000007&from=2027-07-05&to=2027-07-06
Authorization: Bearer <Ahmed's token>
```

```
200 OK

{ "plotId": "c41d0000-0000-4000-8000-000000000007",
  "thresholds": { "percent": 30, "minM3": 5 },
  "days": [
    { "date": "2027-07-05", "plannedGrossM3": 38.33, "recordedM3": 36.0,
      "differenceM3": -2.33, "differencePercent": -6, "flag": null },
    { "date": "2027-07-06", "plannedGrossM3": 38.33, "recordedM3": 60.0,
      "differenceM3": 21.67, "differencePercent": 57, "flag": "MORE_THAN_PLAN",
      "cause": "UNKNOWN",
      "context": { "farmerNote": "pressure was low, left it running longer",
                   "weather": { "et0Mm": 6.4, "rainMm": 0.0, "dataKind": "ESTIMATED",
                                "provider": "Open-Meteo" } } }
  ],
  "note": "A flag shows a large difference. It does not explain it and it is not a saving." }
```


## 9. Events (asynchronous messages)

**MS6 consumes one kind of event and publishes one.**

| Role | Routing key | Queue (PROPOSED) | Other side |
|---|---|---|---|
| Consumer | `water.plan.created`, `water.plan.revised` | `ms6.water-plan` | MS4 publishes |
| Publisher | `irrigation.recorded` | — (MS5 owns `ms5.irrigation-recorded`) | MS5 consumes |

Exchange: `aquawise.events`. Both JSON shapes are in file 00, section 4. The record event, in short:

```json
{ "eventId": "...", "eventType": "IrrigationRecorded", "schemaVersion": 1,
  "recordId": "...", "ownerSub": "...", "farmId": "...", "plotId": "...",
  "date": "2027-07-05", "volumeM3": 36.0, "volumeKind": "ESTIMATED" }
```

**Rules as a consumer**

1. One transaction: insert the `eventId` into `processed_event`, insert the plan days, commit. Then confirm the message.
2. `eventId` already there: do nothing, confirm. A plan day is never stored twice.
3. Same `planId` with a lower `revision` than your copy: ignore.

**Rules as a publisher**

1. Publish after the record is saved. Set `published = true` after sending.
2. Unknown volume: `"volumeM3": null, "volumeKind": "UNKNOWN"`. Never 0.
3. Saving and publishing are two steps. A small job may send unpublished records again. So MS5 may see a duplicate; the `eventId` protects it.

**Tests:** chapter 14, tests 5 to 8.



## Data and rules

## 10. Business logic

**Logic 1: the volume of a record.**

| The farmer gives | Volume | Label |
|---|---|---|
| A volume | That number | DECLARED |
| Minutes **and** flow | `durationMin × 60 × flowLps ÷ 1000` | ESTIMATED |
| Only minutes | `null` | UNKNOWN |

Worked example: 120 minutes at 5 L/s → 120 × 60 × 5 = 36,000 litres = **36 m³**. The formula is used only when the flow is known.

**Logic 2: the comparison of a day.** For one plot and one day:

- `planned` = the `grossM3` of the newest plan for that day (if `grossM3` is `null`, use `cropUseM3` and say so).
- `recorded` = the sum of the records of that day with a known volume.
- `difference = recorded − planned`. `percent = difference ÷ planned × 100`.

**Logic 3: the flag (ASSUMED thresholds; make them settings).** A day is flagged when the difference is larger than 30% of the plan **and** larger than 5 m³.

| Flag | When |
|---|---|
| `MORE_THAN_PLAN` | Recorded is much higher |
| `LESS_THAN_PLAN` | Recorded is much lower |
| `PLAN_WITHOUT_RECORD` | The day is past, a plan exists, no record |
| `RECORD_WITHOUT_PLAN` | A record exists, no plan for that day |
| `VOLUME_UNKNOWN` | A record exists, but its volume is unknown; no comparison |

**Worked example (TEACHING EXAMPLE).**

| Day | Planned | Recorded | Difference | Percent | Flag |
|---|---|---|---|---|---|
| 5 July | 38.33 | 36.00 | −2.33 | −6% | none |
| 6 July | 38.33 | 60.00 | +21.67 | +57% | MORE_THAN_PLAN |

**Logic 4: context, not cause.** For a flagged day, MS6 shows the farmer's note and the weather of that day from MS2. The field `cause` is always `UNKNOWN`. This answers the prediction question of chapter 3: no. MS6 shows Ahmed's note about pressure; it does not say the pressure was the cause.

**What the result does NOT prove.**

- A lower record is not "water saved". The crop may have had too little.
- A higher record is not a "leak". The day may have been hotter, or the flow value may be wrong.
- The record is what the farmer typed. The plan is an estimate. Both can be wrong.

**Edge cases**

1. Two records on the same day for the same plot: add them.
2. A plan revision arrives after the farmer looked at the comparison: the next view uses the new revision. Old flags are computed again, not stored for ever.



## Planned acceptance checks

## 14. Test plan

"Unit" = one rule tested alone. "Integration" = your service with its database, a token, fake MS1, MS2 and Python, and hand-written messages. "Demo" = shown live.

| # | Kind | Scenario | Expected |
|---|---|---|---|
| 1 | Unit | 120 minutes at 5 L/s | 36.0 m³, kind ESTIMATED |
| 2 | Unit | 90 minutes, no flow | Volume `null`, kind UNKNOWN; no 0 anywhere |
| 3 | Unit | Planned 38.33, recorded 36.00 | Difference −2.33, −6%, no flag |
| 4 | Unit | Planned 38.33, recorded 60.00 | +21.67, +57%, `MORE_THAN_PLAN`, cause UNKNOWN |
| 5 | Integration | The same plan event twice | 7 plan rows, not 14 |
| 6 | Integration | Revision 1 after revision 2 | Revision 2 stays |
| 7 | Integration | Save a record | One `irrigation.recorded` message with the same `recordId` |
| 8 | Integration | Save a record with unknown volume | The message has `volumeM3: null`, `volumeKind: UNKNOWN` |
| 9 | Integration | Second user records on Ahmed's plot | 403; no row; no message |
| 10 | Integration | MS1 does not answer | 503; no row; no message |
| 11 | Integration | MS2 does not answer | Analytics returned, `weather: null` for flagged days |
| 12 | Unit | Search every answer for "saved", "saving", "leak" | None found |
| 13 | Integration | Python service stopped | `/leaf-checks` gives 503; records and analytics still work |
| 14 | Unit | Upload a PDF, or a 20 MB image | 415 or 413; nothing is sent to Python |
| 15 | Demo | Record 60 m³ on a 38.33 m³ day | The day is marked, with "cause unknown" |



These business acceptance checks are NOT EXECUTED. Proposed failure responses include 503 for unavailable required dependencies. A denied owner check propagates 403. Java callers forward the validated user JWT.

## UML calculation view

DayComparison depends on PlanDayCopy and IrrigationRecord. Dashed arrows show those calculation inputs; the comparison remains a computed DTO.
