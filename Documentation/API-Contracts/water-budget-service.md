# MS5 Seasonal Water Budget & Supply

> **Status, 30 December 2026.** The service is implemented. This page is the first design of the team, so words such as
> "proposed" or "not executed" describe that moment. The exact current API is in Swagger, and the test results are in
> [TEST-RESULTS.md](../Final/TEST-RESULTS.md).

Business contract of MS5. **Implemented** (every endpoint needs a JWT with the role `farmer`):

- `GET, POST /api/v1/water-sources`, `GET, PUT, DELETE /api/v1/water-sources/{id}`, `GET /api/v1/water-sources/summary`
- `POST, GET /api/v1/water-deliveries`, `PATCH /api/v1/water-deliveries/{id}/received`, `DELETE /api/v1/water-deliveries/{id}`
- `POST /api/v1/storage-readings`
- `GET /api/v1/water-supply-status`, `GET /api/v1/seasonal-water-budget`
- `GET /api/water-budget/daily-need`, `GET /api/water-plans`, `GET /api/v1/irrigation-receipts/{id}`

Public: `GET /hello`, `GET /actuator/health`, `GET /actuator/prometheus` and the Swagger pages.
The sections below were written as the design. Where they differ, the Swagger page of the service shows the real API.

Database ownership is supply_db (MySQL proposed). See [source handbook](../References/05_MS5_Seasonal_Water_Budget_and_Supply_Student_Handbook.md).

## 7. API contract

This is the design table. The implemented endpoints are listed at the top. All need a JWT.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `POST /api/v1/water-sources` | Declare the farm's source | Front end | 201 | 400, 401, 403, 409, 503 |
| `POST /api/v1/water-deliveries` | Enter an expected delivery | Front end | 201 | 400, 401, 403, 404 |
| `PATCH /api/v1/water-deliveries/{id}/received` | Confirm a delivery: date, and volume or duration and flow | Front end | 200 | 400, 401, 403, 404 |
| `POST /api/v1/storage-readings` | Enter a basin reading | Front end | 201 | 400, 401, 403, 404, 422 |
| `GET /api/v1/water-supply-status?farmId=` | Deliveries with lateness; stock projection if storage | Front end | 200 | 401, 403, 404 |
| `GET /api/v1/seasonal-water-budget?plantingId=&months=` | Low, typical, high demand by month, next to declared access | Front end | 200 | 400, 401, 403, 404, 503 |

The `PATCH`, the readings endpoint and the status endpoint are small additions to v1 (file 00, section 7).

**Exchange 1: supply status of a basin owner** (ILLUSTRATIVE / NOT EXECUTED)

```
GET /api/v1/water-supply-status?farmId=9e2b0000-0000-4000-8000-000000000003
Authorization: Bearer <Ahmed's token>
```

```
200 OK

{ "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "source": { "name": "Basin near Plot A", "hasStorage": true, "capacityM3": 200 },
  "deliveries": [
    { "expectedDate": "2027-07-08", "expectedVolumeM3": 100.0,
      "receivedDate": null, "status": "EXPECTED" } ],
  "storageProjection": {
    "status": "PROJECTED", "resultKind": "ESTIMATED",
    "reading": { "volumeM3": 150.0, "readAt": "2027-07-05T05:30:00Z", "kind": "DECLARED" },
    "confirmedOnly": { "lastCoveredDate": "2027-07-07", "firstUncoveredDate": "2027-07-08" },
    "withExpected":  { "lastCoveredDate": "2027-07-10", "firstUncoveredDate": "2027-07-11" },
    "assumedDays": 0 },
  "notes": [ "Only the source you entered is counted.",
             "This projection is true only if your entries are true." ] }
```

**Exchange 2: supply status without storage** (ILLUSTRATIVE / NOT EXECUTED)

```
200 OK

{ "farmId": "5d7a0000-0000-4000-8000-000000000021",
  "source": { "name": "Canal turn", "hasStorage": false },
  "deliveries": [
    { "expectedDate": "2027-07-08", "receivedDate": "2027-07-10", "daysLate": 2,
      "durationMin": 360, "flowLps": null,
      "receivedVolumeM3": null, "volumeKind": "UNKNOWN", "status": "RECEIVED" } ],
  "storageProjection": null,
  "plannedDemandContext": { "from": "2027-07-05", "to": "2027-07-11",
                            "grossM3": 268.33, "resultKind": "ESTIMATED" },
  "notes": [ "No storage declared: no balance and no run-out date are shown.",
             "The planned demand is shown for context only." ] }
```

There is no field named balance, depletion, enough, short or cover in this answer.


## 9. Events (asynchronous messages)

**MS5 consumes. MS5 publishes nothing.**

| Queue (PROPOSED) | Routing keys | From | What MS5 does |
|---|---|---|---|
| `ms5.water-plan` | `water.plan.created`, `water.plan.revised` | MS4 | Saves one `plan_day_copy` per day |
| `ms5.irrigation-recorded` | `irrigation.recorded` | MS6 | Saves one `recorded_use_copy` |

Exchange: `aquawise.events`. The JSON shapes are in file 00, section 4.

**Rules for the consumer**

1. Open a database transaction. Insert the `eventId` into `processed_event`. Insert or update your copies. Commit. **Then** confirm the message.
2. If the `eventId` already exists: do nothing, confirm the message. This is "idempotent": doing it twice changes nothing.
3. Plan events: if a copy with the same `planId` and a **higher** `revision` exists, ignore the event. If the event is higher, replace the days of that plan.
4. Record events: if `volumeM3` is `null`, save it as UNKNOWN. Do not write 0.
5. If saving fails, do not confirm. RabbitMQ will deliver the message again.

**Tests:** chapter 14, tests 7 to 9.



## Data and rules

## 10. Business logic

MS5 owns four pieces of logic. None of them is a crop formula.

**Logic 1: lateness.** `daysLate = receivedDate − expectedDate`. If not received and today is after the expected date: "not received, N days overdue".

**Logic 2: volume of a received delivery.**

| The farmer knows | Volume | Label |
|---|---|---|
| The volume | That number | DECLARED |
| Duration **and** flow | `durationMin × 60 × flowLps ÷ 1000` | ESTIMATED |
| Only the duration | `null` | UNKNOWN |

Example: 6 hours = 360 minutes at 12 L/s: 360 × 60 × 12 ÷ 1,000 = **259.2 m³**. This answers the prediction question of chapter 3. Without the flow, the answer is UNKNOWN.

**Logic 3: stock projection. Only when `hasStorage` is true.**

1. Start from the newest reading. If it is older than 7 days (ASSUMED): status UNKNOWN, ask for a new reading.
2. Go day by day from the reading. Add inflows of that day. Subtract the use of that day.
3. **Use of a day, per plot:** if a record exists for that plot and day (after the reading), use the **recorded** volume. If not, use the **planned** `grossM3`. Never both.
4. A past day with a plan and no record uses the planned value and is counted in `assumedDays`.
5. If two plans cover the same plot and day, the newer plan counts.
6. If a capacity is declared, the stock cannot go above it.
7. Give two results: with **confirmed** inflows only (received deliveries), and with **expected** inflows added.
8. `lastCoveredDate` = last day the stock stays at 0 or above. `firstUncoveredDate` = the next day.

**Worked example (TEACHING EXAMPLE).** Reading 150 m³ on 5 July. Plan 38.33 m³ each day.

| Day | Stock at start | Use | Stock at end |
|---|---|---|---|
| 5 July | 150.00 | 38.33 | 111.67 |
| 6 July | 111.67 | 38.33 | 73.33 |
| 7 July | 73.33 | 38.33 | 35.00 |
| 8 July | 35.00 | 38.33 | below zero |

Confirmed only: last covered 7 July, first uncovered 8 July. With the expected 100 m³ on 8 July: the stock lasts through 10 July; first uncovered 11 July.

**The double-count trap.** Ahmed records 36 m³ on 5 July. For that day the use is 36. A wrong program would subtract 36 + 38.33 = 74.33.

**Logic 4: no storage.** Show deliveries, lateness and volume (or UNKNOWN). Show the planned demand of the same days as a separate line "for context". Compute no balance, no ratio, no date.

**Logic 5: season scenarios.** Ask MS4 for LOW, TYPICAL and HIGH. Show the three demand numbers per month. Next to them, show what the farmer declared: the last reading, and expected deliveries of that month (sum of known volumes, and how many have an unknown volume).

**What the results do NOT prove.**

- A projection is true only if the reading, the deliveries and the plan are true. It is "conditional".
- "Low, typical, high" are past years. They are planning scenarios, not a weather prediction.
- For a farm without storage, a delivered volume next to a demand number does not say the crop had enough. The soil's state is unknown.

**Edge cases**

1. A plan day has `grossM3 = null` (no efficiency declared): the projection status is UNKNOWN with `missing: ["efficiencyFraction"]`.
2. The farmer irrigates from a second source: his records lower the basin on screen although the basin was not used. The note "Only the source you entered is counted" must be visible.



## Planned acceptance checks

## 14. Test plan

"Unit" = one rule tested alone. "Integration" = your service with its database, a token, fake MS1 and MS4, and hand-written messages. "Demo" = shown live.

| # | Kind | Scenario | Expected |
|---|---|---|---|
| 1 | Unit | Reading 150 m³ on 5 July; plan 38.33 a day; no inflow | Last covered 7 July; first uncovered 8 July |
| 2 | Unit | Test 1 plus expected 100 m³ on 8 July | Confirmed only: 8 July. With expected: first uncovered 11 July |
| 3 | Unit | Test 1 plus a record of 36 m³ on 5 July | That day counts 36, not 74.33 |
| 4 | Unit | Capacity 200 m³; stock 180; confirmed inflow 100 | Stock becomes 200, not 280 |
| 5 | Unit | Reading 8 days old | Status UNKNOWN |
| 6 | Unit | Source without storage | `storageProjection` is `null`; the answer has no balance, date, ratio, "enough" or "short" |
| 7 | Integration | The same `eventId` delivered twice | One set of rows |
| 8 | Integration | Revision 1 arrives after revision 2 | Revision 2 stays |
| 9 | Integration | Record event with `volumeM3: null` | Saved as UNKNOWN, not 0 |
| 10 | Unit | 360 minutes, no flow | Volume `null`, kind UNKNOWN |
| 11 | Unit | 360 minutes at 12 L/s | 259.2 m³, kind ESTIMATED |
| 12 | Unit | Expected 8 July, received 10 July | `daysLate` 2 |
| 13 | Integration | Second user reads Ahmed's supply status | 403 |
| 14 | Integration | MS4 does not answer the season call | 200 with "scenario unavailable"; no local calculation |
| 15 | Demo | Mark the delivery as received 2 days late | The page shows "2 days late" |



Automated tests cover part of these checks. The full team demo is NOT EXECUTED. Proposed failure responses include 503 for unavailable required dependencies. A denied owner check propagates 403. Java callers forward the validated user JWT.

## Audit clarification

The seasonal-budget draft includes 503 when a required farm-ownership dependency is unavailable. A failed MS4 seasonal calculation may instead produce a 200 response explicitly marking scenarios unavailable, as proposed in D10. The exact unavailable-scenario response schema remains a team decision. `SupplyService.season` implements this answer (`SCENARIO_UNAVAILABLE`).

## UML response view

SupplyStatus is the diagram name for the existing GET supply-status response. It depends on WaterSource, Delivery, StorageReading, PlanDayCopy and RecordedUseCopy. It is calculated output, with no new table.
