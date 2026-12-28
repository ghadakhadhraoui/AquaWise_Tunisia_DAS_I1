# RabbitMQ events

The `aquawise.events` topic exchange carries versioned JSON messages. Consumers use durable service-specific queues and store `(eventId, eventType)` receipts under a unique constraint before processing, making redelivery idempotent. The publisher does not wait for consumer work.

| Routing key | Publisher | Consumers / queues | Payload fields |
|---|---|---|---|
| `water.plan.created` | MS4 | MS5 `ms5.water-plan.v1`; MS6 `ms6.water-plan.v1` | `schemaVersion`, `eventId`, `estimateId`, `plotId`, `ownerSub`, `from`, `to`, `totalM3`, daily plan `{date, plannedM3, etcMm}` |
| `irrigation.recorded` | MS6 | MS5 `ms5.irrigation-recorded.v1` | `schemaVersion`, `eventId`, `recordId`, `plotId`, `ownerSub`, `date`, `volumeM3` |

`eventId` changes for each publication. The stable record/estimate identity is also present so downstream consumers can correlate events. Unknown amounts are not encoded as zero. Future reliability improvements may add an outbox and dead-letter queues; current consumers are idempotent, but publisher/database atomicity is not yet guaranteed.
