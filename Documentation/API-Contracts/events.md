# Proposed RabbitMQ contract

> **Status, 30 December 2026.** The service is implemented. This page is the first design of the team, so words such as
> "proposed" or "not executed" describe that moment. The exact current API is in Swagger, and the test results are in
> [TEST-RESULTS.md](../Final/TEST-RESULTS.md).

## 4. Events (asynchronous)

"Asynchronous" means: the sender says "this happened" and does not wait.

| Event | Routing key | Publisher | Consumers | Queue names (PROPOSED) |
|---|---|---|---|---|
| `WaterPlanCreated` | `water.plan.created` | MS4 | MS5, MS6 | `ms5.water-plan`, `ms6.water-plan` |
| `WaterPlanRevised` | `water.plan.revised` | MS4 | MS5, MS6 | same two queues |
| `IrrigationRecorded` | `irrigation.recorded` | MS6 | MS5 | `ms5.irrigation-recorded` |

One topic exchange for all: `aquawise.events` (PROPOSED). `schemaVersion` is `1` for all three.

**Naming.** The proposal v1 uses the routing keys above and the type name `WaterPlanCreated`. This file keeps both: the routing key is the address on RabbitMQ, the `eventType` is the name inside the JSON. No other names are allowed.

### 4.1 Water plan event (ILLUSTRATIVE / NOT EXECUTED)

```json
{
  "eventId": "0d9f6c1e-0000-4000-8000-000000000001",
  "eventType": "WaterPlanCreated",
  "schemaVersion": 1,
  "occurredAt": "2027-07-04T18:02:05Z",
  "producer": "ms4-water-demand",
  "planId": "3f6a0000-0000-4000-8000-000000000041",
  "revision": 1,
  "ownerSub": "user-id-from-the-checked-token",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "days": [
    { "date": "2027-07-05", "cropUseM3": 34.5, "grossM3": 38.33 },
    { "date": "2027-07-06", "cropUseM3": 34.5, "grossM3": 38.33 }
  ]
}
```

- The real message has one line per day of the plan. A weekly total alone is forbidden.
- `grossM3` is `null` when the farmer did not declare an efficiency.
- **Recommended addition to v1:** `cropUseM3` and `plantingId`. Reason: consumers still have a number when `grossM3` is unknown.

### 4.2 Irrigation recorded event (ILLUSTRATIVE / NOT EXECUTED)

```json
{
  "eventId": "5a1b0000-0000-4000-8000-000000000002",
  "eventType": "IrrigationRecorded",
  "schemaVersion": 1,
  "occurredAt": "2027-07-05T17:40:00Z",
  "producer": "ms6-irrigation-journal",
  "recordId": "aa010000-0000-4000-8000-000000000099",
  "ownerSub": "user-id-from-the-checked-token",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "date": "2027-07-05",
  "volumeM3": 36.0,
  "volumeKind": "ESTIMATED"
}
```

- `volumeM3` is `null` and `volumeKind` is `UNKNOWN` when the farmer knows only the hours.

### 4.3 Rules for every consumer

1. Save the `eventId` in a table with a unique rule. Save it in the same database transaction as your own rows.
2. If the `eventId` is already there, do nothing and confirm the message.
3. For plan events, keep only the highest `revision` for one `planId`. Ignore older ones.
4. Confirm ("ack") the message only after your data is saved.
5. Never say "exactly once". RabbitMQ can deliver a message again (VERIFIED, RabbitMQ reliability guide).
6. Never say the database save and the publish are one atomic step. They are two steps.

---



RabbitMQ now carries these events between MS4, MS5 and MS6. The payloads above are the design examples of the first proposal.

## Shared proposed data and error conventions

These shared rules describe planned business interfaces, NOT IMPLEMENTED in the Hello evaluation.

## 5. One contract for IDs, units, time, owner, labels and errors

### 5.1 IDs and time

| Topic | Rule |
|---|---|
| IDs | UUID text, for example `c41d0000-0000-4000-8000-000000000007`. |
| A day | Local date in Tunisia, zone `Africa/Tunis`, format `2027-07-05`. |
| A moment | UTC time, format `2027-07-04T18:02:05Z`. |
| Rounding | Store full numbers. Round only on the screen. Add first, round after. |

### 5.2 Units (the field name ends with the unit)

| Quantity | Unit | Field name |
|---|---|---|
| Area | square metre | `areaM2` |
| Reference evapotranspiration | millimetre | `et0Mm` |
| Crop evapotranspiration | millimetre | `etcMm` |
| Rain | millimetre | `rainMm` |
| Water volume for the crop | cubic metre | `cropUseM3` |
| Water volume to apply | cubic metre | `grossM3` |
| Other volume | cubic metre | `volumeM3` |
| Flow | litre per second | `flowLps` |
| Duration | minute | `durationMin` |
| Efficiency | number from 0 to 1 | `efficiencyFraction` |
| Temperature | degree Celsius | `temperatureC` |
| Soil acidity | pH number | `ph` |

### 5.3 Labels that say where a number comes from

Every number shown to the farmer has one label, in a field that ends with `Kind`.

| Label | Meaning | Example |
|---|---|---|
| `DECLARED` | The farmer typed it. Nobody checked it. | area, flow, a delivery |
| `FORECAST` | A weather provider predicts it for the next days. | ET0 for next week |
| `ESTIMATED` | Our formula computed it from other values. | `etcMm`, `grossM3` |
| `SCENARIO` | Built from past years. It is not a prediction. | low, typical, high month |
| `UNKNOWN` | We cannot give a number. | volume when flow is missing |

- **Never use the word "measured".** The project has no instrument.
- **UNKNOWN is not zero.** Unknown is `null` in JSON with the label `UNKNOWN`. Zero means "we know it is zero".
- Saved demo data carries `"demoData": true`. (v1 calls this the `DEMO_DATA` label. This file makes it a true/false field so that the five labels stay simple.)

### 5.4 Owner check

- The owner ID is the `sub` value inside the checked JWT. It is called `ownerSub`.
- A service never reads the owner from the request body or from a parameter.
- MVP: one farm has one owner. No workers, no invitations, no sharing.
- Keycloak answers "who are you?" (authentication). MS1 answers "is this farm yours?" (authorization).
- Copies made from events keep the `ownerSub` of the event. In the MVP an owner never changes, so the copy stays true. If sharing is added later, this rule must change.

### 5.5 Errors

One error body for all services (PROPOSED):

```json
{ "code": "PLOT_NOT_OWNED", "message": "This plot belongs to another user.", "missing": [] }
```

| Status | When |
|---|---|
| 400 | The JSON is wrong (bad type, negative area). |
| 401 | No token, or a bad token. |
| 403 | The token is good, but the data belongs to another user. |
| 404 | The ID does not exist. |
| 409 | The action conflicts with existing data. |
| 422 | The JSON is correct, but data needed for the business rule is missing. `missing` lists it. |
| 503 | Another service or provider did not answer. |

---
