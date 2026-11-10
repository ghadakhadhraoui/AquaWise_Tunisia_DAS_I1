# RabbitMQ events

Proposed durable topic exchange `aquawise.domain`. Each consumer owns its queue. Use persistent messages, publisher confirms and acknowledgement after durable processing.

## WaterConsumptionRecorded.v1

- Routing key `irrigation.water-consumption-recorded.v1`
- Publisher MS4, consumer MS5
- Trigger is the first accepted task transition to `COMPLETED` with measured actual volume. Completion and outbox insert use one MySQL transaction. Replaying the same request key returns the original result. A conflicting completion returns 409.
- MS5 inserts a MongoDB record with unique `eventId` and `taskId`, then acknowledges delivery. Summaries aggregate those records so replay cannot double count.

```json
{
  "eventType": "WaterConsumptionRecorded",
  "schemaVersion": 1,
  "eventId": "b8eb3ca7-349b-49fd-91fa-ce847af8e94f",
  "occurredAt": "2026-11-10T08:00:00Z",
  "farmId": "1b39b10d-dbe4-4f45-93ed-f0870af058d6",
  "fieldId": "3ef6c290-08d1-47c2-b317-1ad4db753c44",
  "taskId": "695ce554-2a9a-47c7-af7e-57971010ad33",
  "plannedM3": 12.5,
  "actualM3": 13.1
}
```

Example quantities are illustrative. MS5 matches any available effective tariff snapshot. Leave cost unavailable when the requested data is unpriced and expose `unpricedM3`.

## FarmRegistered.v1

- Routing key `farm.registered.v1`
- Publisher MS1, consumer Common
- Required fields `eventType=FarmRegistered`, `schemaVersion=1`, `eventId`, `occurredAt`, `farmId`, `ownerSubject`
- Common idempotently ensures the owner membership using the farm and subject IDs. No other service grants farm access before this write. Pending readiness can be inferred from the absence of an owner membership.

## Delivery failures

An unavailable broker leaves records in the source outbox for retry with backoff. Consumer transient failures retry with a bounded policy. Invalid or exhausted messages enter a dead-letter queue for inspection and replay with the same event ID. Monitor backlog age, retry counts and duplicate handling. Add fields compatibly within a major schema version.
