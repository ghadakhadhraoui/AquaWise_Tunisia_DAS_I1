# Planned RabbitMQ events

Durable topic exchange aquawise.domain uses persistent messages, publisher confirms and acknowledgement after durable processing. All fields shown are required.

## WaterConsumptionRecorded.v1

Publisher is MS5 – Smart Irrigation Planning. Consumer is MS6 – Water Consumption & Analytics. Routing key is irrigation.water-consumption-recorded.v1.

```json
{
  "eventType": "WaterConsumptionRecorded",
  "schemaVersion": 1,
  "eventId": "b8eb3ca7-349b-49fd-91fa-ce847af8e94f",
  "occurredAt": "2026-11-11T08:00:00Z",
  "farmId": "1b39b10d-dbe4-4f45-93ed-f0870af058d6",
  "fieldId": "3ef6c290-08d1-47c2-b317-1ad4db753c44",
  "taskId": "695ce554-2a9a-47c7-af7e-57971010ad33",
  "plannedVolumeM3": 12.5,
  "measuredVolumeM3": 13.1,
  "measurementMethod": "MANUAL"
}
```

Example volumes are illustrative. Volume fields are nonnegative BigDecimal values, IDs are UUIDs, occurredAt is completion time and measurementMethod is MANUAL, SENSOR or IMPORTED.

MS5 saves task completion and an outbox row in one MySQL transaction. The relay retries until broker confirmation. MS6 creates WaterConsumptionRecord with its own recordId and recordedAt, plus the event fields. Unique eventId and taskId indexes prevent double counting. A matching duplicate is acknowledged. Conflicting content for the same event or task is quarantined.

MS5 owns completion evidence. MS6 owns the reporting projection, budgets, prices and reports. A later source correction requires a future versioned correction event. This v1 completion is immutable.

## FarmRegistered.v1

Publisher is MS2 – Farm & Field Management. Consumer is MS1 – User & Access Management. Routing key is farm.registered.v1.

```json
{
  "eventType": "FarmRegistered",
  "schemaVersion": 1,
  "eventId": "dc036c88-c7d3-4ce8-a325-7046b3352557",
  "occurredAt": "2026-11-11T07:00:00Z",
  "farmId": "1b39b10d-dbe4-4f45-93ed-f0870af058d6",
  "ownerKeycloakUserId": "keycloak-opaque-subject"
}
```

MS2 derives ownerKeycloakUserId from authenticated identity and saves Farm plus outbox atomically. MS1 idempotently ensures UserProfile and one OWNER FarmMembership. Profile attributes come from trusted identity claims or profile synchronization after sign-in. Scoped access begins after membership exists.

## Failures and versions

A broker outage leaves outbox records pending. A consumer acknowledges only after its local write. Retry transient failures with bounded backoff. Dead-letter invalid or exhausted messages for inspection and replay with the same eventId. Monitor lag and errors. Report generatedAt explains when the local query ran; recently unprocessed events may be absent.

These v1 payloads are design drafts. Breaking changes after implementation require new versions. Outbox persistence is infrastructure detail outside the business class diagrams.
