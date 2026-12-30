# 07 · Integration package — MS5 Water Budget (Emna) ↔ MS4 Water Demand (Omar)

Status words: **VERIFIED IN CODE** = both sides read at commit 29bcdae · **TESTED** = covered by an MS4 automated test ·
**LIVE** = run with the real MS5 and RabbitMQ (not done yet) · **PROPOSED** = needs your agreement · **MISSING** = to do.

| Direction | What | Status |
|---|---|---|
| MS4 → MS5 (RabbitMQ) | `water.plan.created`, `water.plan.revised` → queue `ms5.water-plan` | VERIFIED IN CODE; event JSON TESTED in MS4 |
| MS4 → MS5 (RabbitMQ) | `water.plan.deleted` (new: DELETE of a weekly plan) | PROPOSED — **MISSING in MS5** (no binding) |
| MS5 → MS4 (OpenFeign) | `POST /internal/water-estimates/season` (`SeasonClient`) | VERIFIED IN CODE, MS4 side TESTED |
| MS5 → MS4 (OpenFeign) | `GET /api/v1/water-estimates/preview` (`WaterDemandClient`) | VERIFIED IN CODE, MS4 side TESTED |

Example values: see [09-TEAM-SCENARIO.md](09-TEAM-SCENARIO.md) (planting `7b0c…0012`, plot `c41d…0007`, plan `3f6a…0041`).

## 1. What MS4 provides to MS5

### 1.1 Events on the shared exchange `aquawise.events` (topic, durable)

| Routing key | `eventType` | Sent when | `revision` | `days` |
|---|---|---|---|---|
| `water.plan.created` | `WaterPlanCreated` | first calculation (`POST /week`, `POST /water-plans`) | 1 | the planned days |
| `water.plan.revised` | `WaterPlanRevised` | same plan calculated again (`POST /week` again, `PUT /week/{id}`) | ≥ 2 | the new days (can be fewer) |
| `water.plan.deleted` | `WaterPlanDeleted` | `DELETE /week/{id}` | **the latest revision (unchanged)** | `[]` (empty) |

Message: JSON, content type `application/json`, UTF-8. Example (`WaterPlanRevised`, 2 of the 3 days shown):

```json
{
  "eventId": "0d7e4a8a-2f1b-4c55-9a51-3f0b6f1c2d11",
  "eventType": "WaterPlanRevised",
  "schemaVersion": 1,
  "occurredAt": "2027-07-04T18:05:00.123Z",
  "producer": "ms4-water-demand",
  "planId": "3f6a0000-0000-4000-8000-000000000041",
  "revision": 2,
  "ownerSub": "<sub of the farmer token>",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "days": [
    { "date": "2027-07-05", "cropUseM3": 34.5, "grossM3": 38.333333333333333333333333333333 },
    { "date": "2027-07-06", "cropUseM3": 35.65, "grossM3": 39.611111111111111111111111111111 }
  ]
}
```

`WaterPlanDeleted` has the same fields, with `"days": []` and the plan's latest `revision`.

| Field | Type | Unit | Null? | Read by MS5 today |
|---|---|---|---|---|
| `eventId` | UUID | — | never | yes (dedup, table `processed_event`) |
| `eventType` | text | — | never | yes |
| `schemaVersion` | int = 1 | — | never | yes |
| `occurredAt` | ISO instant (UTC) | — | never | yes (`plannedAt`) |
| `producer` | `ms4-water-demand` | — | never | no |
| `planId` | UUID | — | never | yes |
| `revision` | int ≥ 1 | — | never | yes |
| `ownerSub` | text | — | never | yes |
| `farmId` | UUID | — | never for weekly plans, **null for one-day plans** | yes |
| `plotId` | UUID | — | never | yes |
| `plantingId` | UUID | — | **null for one-day plans** | no |
| `days[].date` | ISO date | — | never | yes |
| `days[].cropUseM3` | decimal | m³ | never | yes |
| `days[].grossM3` | decimal (30 decimals) | m³ | **null when the plot efficiency is unknown** | yes |

Delivery is **at least once**: MS4 saves the event in its outbox table (same transaction as the plan) and retries
every 20 s while RabbitMQ is down. A consumer must drop a known `eventId` (MS5 does) and never let an older revision
replace a newer one (MS5 does).

### 1.2 `POST /internal/water-estimates/season` (MS5 → MS4, not reachable through the Gateway)

Called by your `SeasonClient` (Eureka name `ms4-water-demand`, contextId `season-demand`) with the user token, three
times (LOW, TYPICAL, HIGH). MS4 requires the `farmer` role (the user token you forward has it).

Request:

```json
{ "plantingId": "7b0c0000-0000-4000-8000-000000000012", "scenario": "TYPICAL", "fromMonth": "2027-07", "months": 3 }
```

| Field | Type | Rule |
|---|---|---|
| `plantingId` | UUID | required, the MS3 `publicId` |
| `scenario` | `LOW` / `TYPICAL` / `HIGH` | required |
| `fromMonth` | text `yyyy-MM` | required |
| `months` | integer 1–12 | required |

Answer 200 (numbers rounded here; MS4 sends 16 significant digits):

```json
{
  "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "cropCode": "TOMATO",
  "scenario": "TYPICAL",
  "resultKind": "SCENARIO",
  "methodVersion": "fao56-single-kc-v1",
  "climateSource": "Open-Meteo archive 2016-2025",
  "demoData": false,
  "months": [
    { "month": "2027-07", "seasonDays": 31, "et0Mm": 186, "meanKc": 1.1395, "etcMm": 211.94, "cropUseM3": 1059.70, "grossM3": 1177.44 },
    { "month": "2027-08", "seasonDays": 23, "et0Mm": 127.61, "meanKc": 0.9283, "etcMm": 118.47, "cropUseM3": 592.34, "grossM3": 658.15 }
  ],
  "note": "Built from past years. Not a prediction. Rain is not subtracted."
}
```

How the example is built: July typical ET0 186 mm, August 172 mm × 23/31 (the crop leaves the field on 23 August);
`meanKc` = mean of the daily MS3 Kc; `cropUseM3` = `etcMm` × 5000 / 1000; `grossM3` = `cropUseM3` / 0.9.
September is left out (the crop is not in the field).

Read by MS5 (`SeasonClient.Season`): `plantingId`, `plotId`, `farmId`, `cropCode`, `climateSource`, `demoData`,
`months[].month`, `months[].seasonDays`, `months[].cropUseM3`, `months[].grossM3`. `grossM3` is null when the
efficiency is unknown.

| MS4 answers | When | Your `SupplyService.season` today |
|---|---|---|
| 200 | OK | builds the budget |
| 400 | missing field, `months` not 1–12, bad `scenario` / `fromMonth` | 400 |
| 401 / 403 / 404 | token / planting or plot of another farmer / unknown planting (from MS3 or MS1) | 401 / 403 / 404 |
| 422 | crop not in the field in these months, plot without coordinates, `ET0_MISSING` | 422 |
| 503 | MS1, MS2 or MS3 down or too slow | "unavailable" answer |

Error body: Spring `ProblemDetail` (`{"type","title","status","detail","instance"}`).

This endpoint **never saves**. The seasons that a farmer saves use another, public endpoint of MS4
([13](13-SEASONAL-HISTORY.md)); nothing changes for MS5. Since then MS4 also answers 422 when MS3 gives a missing or
duplicate Kc day (before, the total was silently too low), and `demoData` is true when MS1, MS2 **or** MS3 says so.

### 1.3 `GET /api/v1/water-estimates/preview?et0&kc&areaM2&efficiency`

Called by your `WaterDemandClient` (used by `GET /api/water-budget/daily-need`).

`GET /api/v1/water-estimates/preview?et0=6&kc=1.15&areaM2=5000&efficiency=0.9` → 200:

```json
{ "etcMm": 6.8999999999999995, "cropUseM3": 34.5, "grossM3": 38.333333333333336 }
```

Rules: `et0` ≥ 0 (mm/day), `kc` ≥ 0, `areaM2` > 0 (m²), 0 < `efficiency` ≤ 1 → else **400** ProblemDetail.
401 without token, 403 without the `farmer` role. Values are `double` (the small rounding shown is normal).

## 2. What MS5 provides to MS4

Nothing. MS4 does not call MS5 and does not read MS5 events.

## 3. Already implemented

| Side | What | Where |
|---|---|---|
| MS5 | queue `ms5.water-plan` bound to created/revised, dedup by `eventId`, newest revision wins, days replaced | `IrrigationInbox.bindings`, `IrrigationInbox.receivePlan`, `supply/PlanDayRepository` |
| MS5 | season budget with three scenarios, error mapping | `supply/SupplyService.season`, `client/SeasonClient` |
| MS5 | daily need through the MS4 preview | `controller/BudgetController.dailyNeed`, `client/WaterDemandClient` |
| MS4 | outbox + retry every 20 s; created / revised / deleted events | `messaging/publisher/PlanOutbox.java`, `messaging/event/WaterPlanEvent.java` |
| MS4 | season endpoint, preview endpoint, `farmer` role check | `controller/SeasonEstimateController.java`, `controller/WaterDemandController.java`, `security/SecurityConfig.java` |
| MS4 | tests: event JSON has every field MS5 reads; outbox retry; season; preview; 401/403 | `integration/WeeklyPlanIntegrationTest`, `messaging/publisher/PlanOutboxTest`, `service/SeasonEstimatesTest`, `integration/SecurityRulesTest` |

## 4. Missing or incompatible

1. **MISSING — `water.plan.deleted` is not bound in MS5.** Today a deleted MS4 plan stays in MS5 (no error: RabbitMQ
   does not route the message to `ms5.water-plan`).
2. **Pitfall for the delete:** the delete event carries the **same** revision as the last plan. Your current check
   `existsByPlanIdAndRevisionGreaterThanEqual(planId, revision)` would skip it. The delete must be handled
   **before** that check, with a "strictly greater" test (code below).
3. Not tested live yet (no Docker on the MS4 computer).

## 5. What you (Emna) need to do

Only for the new DELETE (about 10 lines in `IrrigationInbox.java` and `supply/PlanDayRepository.java`):

```java
// IrrigationInbox.bindings(): add one binding
BindingBuilder.bind(plan).to(exchange).with("water.plan.deleted")

// IrrigationInbox.receivePlan(): accept the new type, and handle it before the "same or newer revision" check
var event = read(message, "WaterPlanCreated", "WaterPlanRevised", "WaterPlanDeleted");
UUID planId = uuid(event, "planId"), plotId = uuid(event, "plotId");
int revision = event.path("revision").asInt();
if (revision < 1 || !event.path("days").isArray()) throw new AmqpRejectAndDontRequeueException("Invalid plan event");
if ("WaterPlanDeleted".equals(event.path("eventType").asString())) {
    // A plan calculated again after the delete has a higher revision: then this delete is old and ignored.
    if (!seen(event) && !plans.existsByPlanIdAndRevisionGreaterThan(planId, revision)) plans.deletePlan(planId);
    return;
}
// ... the existing code continues unchanged (seen / existsByPlanIdAndRevisionGreaterThanEqual / deletePlan / save)

// PlanDayRepository: add
boolean existsByPlanIdAndRevisionGreaterThan(UUID planId, int revision);
```

Nothing to change for the season and preview calls.

## 6. Test commands (PowerShell, stack started, variables from [09](09-TEAM-SCENARIO.md))

```powershell
$H = @{ Authorization = "Bearer $FARMER" }; $G = 'http://localhost:18080'
# Preview through MS5 → MS4
Invoke-RestMethod "$G/ms5/api/water-budget/daily-need?et0=6&kc=1.15&areaM2=5000&efficiency=0.9" -Headers $H
# Season budget through MS5 → MS4 (3 calls to /internal/water-estimates/season)
Invoke-RestMethod "$G/ms5/api/v1/seasonal-water-budget?plantingId=$PLANTING&months=3" -Headers $H | ConvertTo-Json -Depth 4
# Plan days received by RabbitMQ (after step 4 of the scenario, wait 25 s)
(Invoke-RestMethod "$G/ms5/api/water-plans" -Headers $H) | Where-Object planId -eq $plan.planId | Select-Object planDate, revision, grossM3
# Queue bindings: after your change, water.plan.deleted must be listed
# Broker user/password: RABBITMQ_USER / RABBITMQ_PASSWORD (values configured in Backend/docker-compose.yml)
$env:RABBITMQ_USER = "<broker user>"; $env:RABBITMQ_PASSWORD = "<broker password>"
curl.exe -s -u "$($env:RABBITMQ_USER):$($env:RABBITMQ_PASSWORD)" "http://localhost:15672/api/queues/%2F/ms5.water-plan/bindings"
```

Expected: `etcMm` 6.9, `cropUseM3` 34.5, `grossM3` 38.33; three scenarios; 7 rows with `revision` 1 (3 rows with
`revision` 2 after the PUT); bindings `water.plan.created` and `water.plan.revised` (+ `water.plan.deleted` after your
change); after the DELETE of step 9, no row left for this `planId` (only after your change).

## 7. Acceptance checklist

- [ ] A weekly plan created in MS4 appears in `GET /ms5/api/water-plans` within 25 s.
- [ ] After `PUT {"days":3}`, MS5 keeps only the 3 days of revision 2.
- [ ] The same event delivered twice changes nothing.
- [ ] `seasonal-water-budget` returns LOW / TYPICAL / HIGH; 403 for another farmer's planting.
- [ ] `daily-need` returns 6.9 / 34.5 / 38.33 for the example values.
- [ ] (after your change) A DELETE in MS4 removes the plan's days in MS5; a later recalculation brings them back.

## 8. Message for Emna

> Hi Emna! The MS4 events did not change for created/revised (same JSON, schemaVersion 1), and your season and
> daily-need calls keep working (MS4 now also checks the `farmer` role, and the user token you forward has it).
> New: MS4 has PUT and DELETE for weekly plans. A PUT sends `water.plan.revised` (sometimes with fewer days — your code
> already replaces the days). A DELETE sends `water.plan.deleted` (`eventType: WaterPlanDeleted`, empty `days`,
> **same revision as the last plan**). To forget deleted plans, please bind `water.plan.deleted` and handle it before
> your "same or newer revision" check — the ~10 lines are in section 5 of
> `Backend/water-demand-service/docs/07-MS5-CONTRACT.md`. Thanks!
