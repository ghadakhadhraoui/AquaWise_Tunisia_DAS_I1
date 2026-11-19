# Integration contracts

All business interfaces are PROPOSED. The runnable demo exposes six independent GET /hello endpoints and Actuator health. The Python initialization health reports modelLoaded false. A successful hello does not verify business APIs, ownership or infrastructure.

## 3. REST calls between services (synchronous)

"Synchronous" means: the caller waits for the answer before it continues.

| Caller | Receiver | What the caller needs | Why it must wait | If the receiver is down |
|---|---|---|---|---|
| MS2 | MS1 | Is this user the owner of the plot? Where is the plot? | Soil data is private. | MS2 refuses with 503. No soil is shown or changed. |
| MS3 | MS1 | Plot, owner, location | A crop assessment is about one real plot. | 503. No assessment. |
| MS3 | MS2 | Soil and climate for the plot | Checks need this data. | The check result is UNKNOWN. The assessment is still returned. |
| MS4 | MS1 | Area, efficiency | The formula needs the area. | 503. No estimate is saved. |
| MS4 | MS2 | Daily ET0, rain; monthly climate | The formula needs ET0. | 503. No estimate is saved. |
| MS4 | MS3 | Planting and daily Kc | The formula needs Kc. | 503. No estimate is saved. |
| MS5 | MS1 | Is this user the owner of the farm? | Water sources are private. | 503. Nothing is created. |
| MS5 | MS4 | Seasonal estimate for low, typical, high | Only MS4 may compute water demand. | The budget shows "scenario unavailable". MS5 never computes it alone. |
| MS6 | MS1 | Is this user the owner of the plot? | Records are private. | 503. The record is not created. |
| MS6 | MS2 | Weather of past days | Context for an unusual day. | The comparison is shown without weather context. |
| MS6 | Python | Class of a leaf image | The farmer waits for the result. | Only the leaf feature says "unavailable". |

Rules for all REST calls:

1. The caller forwards the user's token (JWT). It never sends a user ID as a parameter.
2. Use the workshop tool for calls (OpenFeign, Workshop 4 in the module sheet, VERIFIED).
3. Set a timeout. ASSUMED: 3 seconds connect, 5 seconds read.
4. Paths that start with `/internal/` are for services only. The Gateway has no route to them.

---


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
| `DECLARED` | The farmer typed it. Nobody checked it. | area, flow, soil pH, a delivery |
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


## 6. Gateway routes (PROPOSED)

| Path | Goes to |
|---|---|
| `/api/v1/farms/**`, `/api/v1/plots/**` | MS1 |
| `/api/v1/environment/**`, `/api/v1/climate/**` | MS2 |
| `/api/v1/crops/**`, `/api/v1/crop-assessments/**`, `/api/v1/plantings/**` | MS3 |
| `/api/v1/water-estimates/**` | MS4 |
| `/api/v1/water-sources/**`, `/api/v1/water-deliveries/**`, `/api/v1/storage-readings/**`, `/api/v1/water-supply-status/**`, `/api/v1/seasonal-water-budget/**` | MS5 |
| `/api/v1/irrigation-records/**`, `/api/v1/irrigation-analytics/**`, `/api/v1/leaf-checks/**` | MS6 |

> **Architecture decision needed (Gateway).** Spring Cloud Gateway can create routes automatically from Eureka. The default pattern is `/serviceId/**` (VERIFIED, Gateway documentation). With that setting, a path like `/ms1-farm-plot/internal/...` would be reachable from outside. **Minimum correction:** write the routes by hand as in the table. Do not turn on the automatic routes.

Proposed service names in Eureka: `ms1-farm-plot`, `ms2-agro-environment`, `ms3-crop-suitability`, `ms4-water-demand`, `ms5-water-budget`, `ms6-irrigation-journal`, `shared-leaf-screening`.

---



## Service contracts

- [MS1 Farm & Plot Management](farm-plot-service.md)
- [MS2 Agro-Environment](agro-environment-service.md)
- [MS3 Crop Suitability & Seasons](crop-suitability-service.md)
- [MS4 Water Demand Estimates](water-demand-service.md)
- [MS5 Seasonal Water Budget & Supply](water-budget-service.md)
- [MS6 Irrigation Journal & Analytics](irrigation-journal-service.md)
- [RabbitMQ events](events.md)
- [Shared Python screening](shared-leaf-screening.md)

See [contract reconciliation](../REFERENCE-DECISIONS.md). The proposed Java REST dependency graph is acyclic. MS1 calls no business service, MS2 calls MS1, MS3 calls MS1/MS2, MS4 calls MS1/MS2/MS3, MS5 calls MS1/MS4, and MS6 calls MS1/MS2/Python. Event feedback is asynchronous and does not create a synchronous call cycle. The all-callers JWT rule has an explicit exception for private-network Python inference, which receives image and cropCode only.

## Latest MS2 design

The [MS2 handbook](../References/02_MS2_Agro_Environment_Student_Handbook.md#environmental-alerts-and-notifications-design-extension) adds planned environmental alerts and private notifications. This is documentation only: the main evaluation implements six Hello endpoints and Eureka, without business APIs or database migrations.
