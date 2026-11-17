# Proposed RabbitMQ contract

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



No broker or publisher/consumer is implemented. The exact illustrative payloads above are design examples. See [decisions](../REFERENCE-DECISIONS.md) for event ID and revision tie cases.
