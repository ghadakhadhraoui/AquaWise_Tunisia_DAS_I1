# Communication between the services

## Now: OpenFeign (the caller waits)

A client names a service, not an address: `@FeignClient(name = "ms3-crop-suitability")`. Eureka gives the address. The token
of the farmer is passed on, so every service checks the owner itself.

| Caller | Asks | For | Client class |
|---|---|---|---|
| MS2, MS3, MS4, MS5, MS6 | MS1 | Is this land yours? Area, efficiency, place | `FarmPlotClient`, `CropFarmClient`, `FarmClient` |
| MS3 | MS2 | Temperature of the season, soil pH | `SuitabilityChecks.java` |
| MS4 | MS3, MS2 | Daily Kc, forecast, past climate | `client/ms3`, `client/ms2` |
| MS5 | MS4 | Seasonal demand | `SeasonClient`, `WaterDemandClient` |
| MS6 | MS2, Python | Weather of a day, leaf photo | `WeatherClient`, `LeafClient` |

Example, "create a weekly plan":

```mermaid
sequenceDiagram
  Browser->>Gateway: POST /ms4/api/v1/water-estimates/week + token
  Gateway->>MS4: same request, found through Eureka
  MS4->>MS3: daily Kc of my planting
  MS4->>MS1: area and efficiency of my plot
  MS4->>MS2: ET0 and rain of these days
  MS4->>MS4: calculate, then save plan + days + event together
  MS4-->>Browser: 201 with the plan
  MS4-)RabbitMQ: water.plan.created
  RabbitMQ-)MS5: copy of the planned days
  RabbitMQ-)MS6: copy of the planned days
```

## Later: RabbitMQ (nobody waits)

Exchange `aquawise.events`, type topic, durable. Messages are JSON.

| Key | Sent by | Received by | Queue |
|---|---|---|---|
| `water.plan.created`, `water.plan.revised`, `water.plan.deleted` | MS4 | MS5, MS6 | `ms5.water-plan`, `ms6.water-plan` |
| `irrigation.recorded`, `irrigation.deleted` | MS6 | MS5 | `ms5.irrigation` |

**Transactional outbox.** MS4 and MS6 write the event in their own database in the same transaction as the data. Then they send it.
If RabbitMQ is stopped, the event waits in the table and is sent again (MS4: every 20 seconds).

**A message can arrive twice.** Every event has an `eventId`. MS5 and MS6 remember it and ignore a repeated one. An older
revision never replaces a newer one, and a deleted plan does not come back.

## When something stops

Tested by really stopping the containers of a separate copy ([TEST-RESULTS.md](TEST-RESULTS.md)).

| Stopped | The farmer sees | After the restart |
|---|---|---|
| RabbitMQ | The plan is saved (201). `aquawise_outbox_waiting` becomes 1 | The event is sent, MS5 has the plan, the counter is 0 |
| MS5 | Nothing: the message waits in its queue | MS5 receives it |
| MS3 | 503 `CROP_SERVICE_UNAVAILABLE`, nothing is saved. Saved estimates stay readable | Works again |
| MS1 | 503: without the owner check nothing is allowed | Works again |
| MS4 | MS5 answers 503 for the demand | Works again |
| Python | Leaf check 503. The journal still works | Works again |
| Only the model file | Colours are saved, with "suggestion not available" | Works again |
