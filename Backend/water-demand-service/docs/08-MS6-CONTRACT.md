# 08 · Integration package — MS6 Irrigation Journal (Firas) ↔ MS4 Water Demand (Omar)

Status words: **VERIFIED IN CODE** = both sides read at commit 29bcdae · **TESTED** = covered by an MS4 automated test ·
**LIVE** = run with the real MS6 and RabbitMQ (not done yet) · **PROPOSED** = needs your agreement · **MISSING** = to do.

| Direction | What | Status |
|---|---|---|
| MS4 → MS6 (RabbitMQ) | `water.plan.created`, `water.plan.revised` → queue `ms6.water-plan` | VERIFIED IN CODE; event JSON TESTED in MS4 |
| MS4 → MS6 (RabbitMQ) | `water.plan.deleted` (new: DELETE of a weekly plan) | PROPOSED — **MISSING in MS6** (no binding) |
| MS6 → MS4 | nothing: MS6 does not call MS4 over HTTP | — |

Example values: see [09-TEAM-SCENARIO.md](09-TEAM-SCENARIO.md) (plot `c41d…0007`, plan `3f6a…0041`, week 2027-07-05 → 07-11).

## 1. What MS4 provides to MS6

Events on the shared exchange **`aquawise.events`** (topic, durable), JSON, content type `application/json`.

| Routing key | `eventType` | Sent when | `revision` | `days` |
|---|---|---|---|---|
| `water.plan.created` | `WaterPlanCreated` | first calculation of a plan | 1 | the planned days |
| `water.plan.revised` | `WaterPlanRevised` | same plan calculated again (`POST /week` again or `PUT /week/{id}`) | ≥ 2 | the new days (can be **fewer**) |
| `water.plan.deleted` | `WaterPlanDeleted` | `DELETE /week/{id}` | **the latest revision (unchanged)** | `[]` |

Example (`WaterPlanCreated`, 2 of the 7 days shown):

```json
{
  "eventId": "5b1f3c2e-7a44-4d0b-9c61-2e8f0a9d4b77",
  "eventType": "WaterPlanCreated",
  "schemaVersion": 1,
  "occurredAt": "2027-07-04T18:00:00.000Z",
  "producer": "ms4-water-demand",
  "planId": "3f6a0000-0000-4000-8000-000000000041",
  "revision": 1,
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

What MS6 reads (record `JournalMessaging.PlanEvent`, unknown fields ignored):

| Field | Type | Unit | Null? |
|---|---|---|---|
| `eventId` | UUID | — | never |
| `eventType` | `WaterPlanCreated` / `WaterPlanRevised` (/ `WaterPlanDeleted`) | — | never |
| `schemaVersion` | int = 1 | — | never |
| `planId` | UUID | — | never |
| `revision` | int ≥ 1 | — | never |
| `plotId` | UUID | — | never |
| `days[].date` | ISO date | — | never |
| `days[].cropUseM3` | decimal | m³ | never |
| `days[].grossM3` | decimal | m³ | **null when the plot efficiency is unknown** (your analytics then uses `cropUseM3`) |

Delivery is **at least once** (MS4 outbox, retry every 20 s). MS6 already drops a known `eventId` and ignores
revisions that are not newer.

## 2. What MS6 provides to MS4

Nothing. (MS6 publishes `irrigation.recorded` / `irrigation.deleted` for MS5; MS4 does not read them.)

## 3. Already implemented

| Side | What | Where |
|---|---|---|
| MS6 | queue `ms6.water-plan` bound to created/revised | `JournalRabbitSetup.journalBindings` |
| MS6 | dedup by `eventId`, newer revision only, removes days missing from a shorter revision | `JournalMessaging.receive`, `ProcessedPlanEventRepository` |
| MS6 | planned vs recorded comparison per day | `AnalyticsService`, `GET /api/v1/irrigation-analytics` |
| MS4 | outbox + retry, three event types, routing keys | `messaging/publisher/PlanOutbox.java`, `messaging/event/WaterPlanEvent.java` |
| MS4 | tests: event JSON has every field MS6 reads, shorter revision, outbox retry | `integration/WeeklyPlanIntegrationTest`, `messaging/publisher/PlanOutboxTest` |

## 4. Missing or incompatible

1. **MISSING — `water.plan.deleted` is not bound in MS6.** Today the planned days of a deleted plan stay in MS6
   (no error: RabbitMQ does not route the message to `ms6.water-plan`).
2. **Pitfall:** the delete event has the **same** revision as the last plan, so the existing check
   `existsByPlanIdAndRevisionGreaterThanEqual` would skip it. Handle the delete with a "strictly greater" check.
3. Your validity check refuses unknown `eventType` values (`AmqpRejectAndDontRequeueException`): this is why the
   binding and the type must be added together.
4. Not tested live yet (no Docker on the MS4 computer).

## 5. What you (Firas) need to do

Only for the new DELETE (about 10 lines in `JournalMessaging.java` and `ProcessedPlanEventRepository`):

```java
// JournalRabbitSetup.journalBindings(): add one binding
BindingBuilder.bind(queue).to(exchange).with("water.plan.deleted")

// JournalMessaging.receive(): accept the new type in the validity check
|| !("WaterPlanCreated".equals(event.eventType()) || "WaterPlanRevised".equals(event.eventType())
     || "WaterPlanDeleted".equals(event.eventType()))

// then, right after "if (processed.existsById(event.eventId())) return;"
if ("WaterPlanDeleted".equals(event.eventType())) {
    // A plan calculated again after the delete has a higher revision: then this delete is old and ignored.
    if (!processed.existsByPlanIdAndRevisionGreaterThan(event.planId(), event.revision())) {
        plans.findByPlanId(event.planId()).forEach(plans::delete);
    }
    processed.save(new ProcessedPlanEvent(event.eventId(), event.planId(), event.revision()));
    return;
}

// ProcessedPlanEventRepository: add
boolean existsByPlanIdAndRevisionGreaterThan(UUID planId, int revision);
```

## 6. Test commands (PowerShell, stack started, variables from [09](09-TEAM-SCENARIO.md))

```powershell
$H = @{ Authorization = "Bearer $FARMER" }; $G = 'http://localhost:18080'
$from = (Get-Date).AddDays(1).ToString('yyyy-MM-dd'); $to = (Get-Date).AddDays(7).ToString('yyyy-MM-dd')
# After step 4 of the scenario (wait 25 s): 7 planned days
(Invoke-RestMethod "$G/ms6/api/v1/irrigation-analytics?plotId=$($plot.id)&from=$from&to=$to" -Headers $H).days |
    Select-Object date, plannedGrossM3, plannedCropUseM3, planBasis
# Queue state and bindings in RabbitMQ
# Broker user/password: RABBITMQ_USER / RABBITMQ_PASSWORD (values configured in Backend/docker-compose.yml)
$env:RABBITMQ_USER = "<broker user>"; $env:RABBITMQ_PASSWORD = "<broker password>"
curl.exe -s -u "$($env:RABBITMQ_USER):$($env:RABBITMQ_PASSWORD)" "http://localhost:15672/api/queues/%2F/ms6.water-plan/bindings"
```

Expected: 7 days with `plannedGrossM3` = `plannedCropUseM3` / 0.9; after `PUT {"days":3}` (step 7) only 3 days keep a
planned value; bindings `water.plan.created`, `water.plan.revised` (+ `water.plan.deleted` after your change); after
the DELETE (step 9) no planned value is left (only after your change).

## 7. Acceptance checklist

- [ ] A weekly plan created in MS4 shows `plannedGrossM3` in `irrigation-analytics` within 25 s.
- [ ] After `PUT {"days":3}` the 4 removed days have no planned value any more.
- [ ] The same event delivered twice changes nothing; an older revision never replaces a newer one.
- [ ] A day with `grossM3: null` uses `cropUseM3` as the plan basis.
- [ ] (after your change) A DELETE in MS4 removes the planned days; a later recalculation brings them back.

## 8. Message for Firas

> Hi Firas! The MS4 plan events did not change for created/revised (same JSON, schemaVersion 1), so MS6 keeps working.
> New: MS4 has PUT and DELETE for weekly plans. A PUT sends `water.plan.revised`, sometimes with fewer days — your code
> already removes the old days, nice. A DELETE sends `water.plan.deleted` (`eventType: WaterPlanDeleted`, empty
> `days`, **same revision as the last plan**). If MS6 should forget the planned volumes of a deleted plan, please bind
> the key, accept the type, and delete the plan's `PlanDayCopy` rows with a "strictly greater revision" check — the
> ~10 lines are in section 5 of `Backend/water-demand-service/docs/08-MS6-CONTRACT.md`. Thanks!
