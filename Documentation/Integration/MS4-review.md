# MS4 Water Demand Estimates

## Implemented API

`GET /api/v1/water-estimates/preview` estimates one day of crop water demand from four required query parameters. It requires no JWT in the local demo, calls no other services, and saves no data.

| Parameter | Meaning | Accepted values |
|---|---|---|
| `et0` | Daily reference evapotranspiration (mm/day) | Finite and ≥ 0 |
| `kc` | Dimensionless crop coefficient for the relevant growth stage | Finite and ≥ 0 |
| `areaM2` | Plot area (m²) | Finite and > 0 |
| `efficiency` | Irrigation efficiency fraction | Finite, > 0 and ≤ 1 (0.9 means 90%) |

HTTP **200** returns `etcMm` (crop evapotranspiration in mm for the day), `cropUseM3` (crop use in m³), and `grossM3` (gross irrigation volume in m³). The estimate uses `ETc = ET0 × Kc`, `cropUseM3 = ETc × areaM2 / 1000`, and `grossM3 = cropUseM3 / efficiency`. It assumes standard, non-water-stressed crop conditions. It excludes rainfall adjustment and soil water balance and does not determine when to irrigate.

HTTP **400** covers missing, malformed, non-finite or out-of-range inputs and a result that exceeds the supported numeric range. The default JSON error includes `timestamp`, `status`, `error`, and `path`.

MS4 also serves `GET /hello` and `GET /actuator/health`, `/actuator/info`, and `/actuator/metrics` on its own port. The generated business specification and UI are available directly at `/v3/api-docs` and `/swagger-ui.html`.

### Standalone MS4 verification

From the repository root, use JDK 25 for this terminal and run the MS4 suite. On Windows, invoke the root Maven Wrapper as follows.

```powershell
$env:JAVA_HOME = 'C:\path\to\jdk-25'
.\mvnw.cmd -B -ntp -pl Backend/water-demand-service verify
```

If your Windows Maven Wrapper cannot read its cache path, use an installed Maven 3.9 installation with the same flags, or set `MAVEN_USER_HOME` in this terminal to a directory junction targeting your Maven cache.

To try the preview on loopback without a registry, start the default-profile JAR in one terminal. Run the curl command in a second terminal.

```powershell
& "$env:JAVA_HOME\bin\java.exe" -jar Backend/water-demand-service/target/water-demand-service-0.1.0-SNAPSHOT.jar --server.address=127.0.0.1 --eureka.client.enabled=false
curl.exe "http://localhost:8084/api/v1/water-estimates/preview?et0=6&kc=1.15&areaM2=5000&efficiency=0.9"
```

The expected result is 6.9 mm ETc, 34.5 m³ crop use and about 38.33 m³ gross demand. Swagger is at http://localhost:8084/swagger-ui.html. To use an existing Eureka server, omit the discovery override and optionally set `EUREKA_SERVER_URL`.

The test suite exercises weekly persistence with Flyway and H2 in MySQL mode. The Feign suite uses synthetic loopback providers, test discovery and signed test JWTs. The live preview uses the default profile. Real MySQL, the team's identity provider and teammate service contracts require separate verification before using weekly plans beyond the tests.

## 7. Weekly plan API and planned seasonal contract

The weekly endpoints are implemented in the opt-in `weekly-plans` profile. Enable `weekly-feign` alongside it to use the JWT resource server and Feign adapters for C7, C4 and C5. The default runtime serves the preview. Weekly creation has been verified with authenticated fixtures and real HTTP against isolated synthetic providers. Teammate integration requires compatible endpoints and the team's issuer and audience configuration.

| Method and path | Status | Success | Errors |
|---|---|---|---|
| `POST /api/v1/water-estimates/week` | Implemented behind profile. Calculates and stores one plan revision and 1–7 daily rows. | 201, with `Location` | 400, 401, 403, 404, 409, 422, 503 |
| `GET /api/v1/water-estimates/week/{planId}` | Implemented behind profile. Reads the latest saved revision for its owner. | 200 | 400, 401, 403, 404 |
| `POST /internal/water-estimates/season` | Planned for MS5. | Proposed 200 | Proposed 400, 401, 403, 404, 422, 503 |

A POST takes a UUID `plantingId`, an ISO local `startDate` (Tunisia), and an integer `days` from 1 through 7. The owner comes from the authenticated principal. A repeat for that owner, planting and start date retains the plan ID and adds a revision. The response includes ISO UTC weather provenance, one row per day in date order, totals and an explicit `demoData` flag. An absent efficiency yields JSON null for the fraction and for daily and total `grossM3`, with `UNKNOWN` labels. Rain is reported separately. Every stored revision begins with `published=false`.

Weekly errors have `code`, `message`, and `missing`. Invalid requests return 400. Missing or unusable provider data returns 422 and leaves the database unchanged. Provider outages or timeouts return 503, and downstream 401, 403, and 404 retain their status. Another authenticated owner receives 403 on a known plan ID, and an unknown plan ID returns 404. The planned seasonal response includes `farmId` and `plotId` for MS5.

**Exchange 1: weekly contract example** (illustrative values rounded for reading; bearer authentication requires the Feign profile and a configured issuer and audience)

```
POST /api/v1/water-estimates/week
Authorization: Bearer <Ahmed's token>

{ "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "startDate": "2027-07-05", "days": 7 }
```

```
201 Created

{ "planId": "3f6a0000-0000-4000-8000-000000000041", "revision": 1,
  "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "methodVersion": "fao56-single-kc-v1",
  "inputs": {
    "areaM2": 5000, "efficiencyFraction": 0.90, "efficiencyKind": "DECLARED",
    "cropCode": "TOMATO", "cropProfileVersion": 1,
    "weatherProvider": "Open-Meteo", "weatherFetchedAt": "2027-07-04T18:02:00Z",
    "weatherStale": false, "weatherKind": "FORECAST" },
  "days": [
    { "date": "2027-07-05", "et0Mm": 6.0, "kc": 1.15, "etcMm": 6.9,
      "rainMm": 0.0, "cropUseM3": 34.5, "grossM3": 38.33, "grossKind": "ESTIMATED" }
  ],
  "totals": { "etcMm": 48.3, "cropUseM3": 241.5, "grossM3": 268.33, "forecastRainMm": 0.0,
    "grossKind": "ESTIMATED" },
  "resultKind": "ESTIMATED", "demoData": false,
  "limits": [
    "Reference crop water use, not a pumping order.",
    "Forecast rain is shown, not subtracted.",
    "No soil water balance: it does not say when to irrigate." ] }
```

(A complete seven-day response would contain seven day lines. Numbers are rounded here for reading.)

**Exchange 2: seasonal scenario for MS5** (ILLUSTRATIVE / NOT EXECUTED)

```
POST /internal/water-estimates/season
Authorization: Bearer <Ahmed's token, forwarded by MS5>

{ "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "scenario": "TYPICAL", "fromMonth": "2027-07", "months": 1 }
```

```
200 OK

{ "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "scenario": "TYPICAL", "resultKind": "SCENARIO",
  "methodVersion": "fao56-single-kc-v1",
  "months": [
    { "month": "2027-07", "et0Mm": 186.0, "meanKc": 1.15, "etcMm": 213.9,
      "cropUseM3": 1069.5, "grossM3": 1188.33 } ],
  "note": "Built from past years. Not a prediction of July 2027." }
```

**Error example.** MS2 answered, but 8 July has no ET0:

```
422 Unprocessable Entity

{ "code": "ET0_MISSING", "message": "No ET0 for one or more days.", "missing": ["et0Mm 2027-07-08"] }
```


## 9. Events (asynchronous messages)

The event contract below is planned. Weekly persistence keeps the publication flag false.

**MS4 publishes. MS4 consumes nothing.**

| | |
|---|---|
| Exchange | `aquawise.events` (topic) |
| Routing keys | `water.plan.created` for revision 1; `water.plan.revised` for a higher revision |
| Publisher | MS4 |
| Consumers | MS5 (queue `ms5.water-plan`) and MS6 (queue `ms6.water-plan`) |
| Schema version | 1 |

The JSON is in file 00, section 4.1. Its key part:

```json
"days": [
  { "date": "2027-07-05", "cropUseM3": 34.5, "grossM3": 38.33 },
  { "date": "2027-07-06", "cropUseM3": 34.5, "grossM3": 38.33 }
]
```

**Rules for the publisher**

1. **One line per day.** Never only a weekly total.
2. Publish **after** the database save succeeded. Never announce a plan that is not saved.
3. The save and the publish are two steps. If the service stops between them, the event is missing. Simple cure (PROPOSED): the `published` flag, and a small job that sends unpublished plans again.
4. Because of rule 3, a consumer may get the same event twice. Each event has an `eventId`, and consumers drop duplicates.
5. A new computation of the same planting and the same start date keeps the `planId` and raises `revision`. Consumers keep the highest revision.

**Tests for the event:** see chapter 14, tests 9 to 11.



## Data and rules

## 10. Business logic

**Step 1: what is a millimetre of water?** One millimetre of water on one square metre is one litre. So "6.9 mm" means 6.9 litres on each square metre.

**Step 2: ETc.** ET0 is the water a reference grass field loses in a day. The crop loses more or less than the grass. Kc is the ratio.

`etcMm = kc × et0Mm`

**Step 3: from millimetres to cubic metres.** Litres = mm × m². One cubic metre is 1,000 litres.

`cropUseM3 = etcMm × areaM2 ÷ 1000`

**Step 4: gross volume (only if the farmer declared an efficiency).** Some water never reaches the roots. Efficiency is the part that does, from 0 to 1.

`grossM3 = cropUseM3 ÷ efficiencyFraction`

**Worked example for one day (TEACHING EXAMPLE).** Kc 1.15, ET0 6.0 mm, area 5,000 m², efficiency 0.90.

| Step | Calculation | Result |
|---|---|---|
| ETc | 1.15 × 6.0 | 6.9 mm |
| Crop use | 6.9 × 5,000 ÷ 1,000 | 34.5 m³ |
| Gross | 34.5 ÷ 0.90 | 38.33 m³ |

**Week.** Add the seven days: ETc 48.3 mm, crop use 241.5 m³, gross 268.33 m³. Add the full numbers first, round after.

**Season (one scenario).** For each month: take the month's ET0 total from MS2 (low, typical or high), multiply by the mean Kc of that month's days, then steps 3 and 4. Example for July with mean Kc 1.15:

| Scenario | ET0 (mm) | ETc (mm) | Crop use (m³) | Gross (m³) |
|---|---|---|---|---|
| LOW | 175 | 201.25 | 1,006.25 | 1,118.06 |
| TYPICAL | 186 | 213.9 | 1,069.5 | 1,188.33 |
| HIGH | 201 | 231.15 | 1,155.75 | 1,284.17 |

**What the result does NOT prove.**

- It is not "pump this much today". The formula does not know how much water is already in the soil.
- ETc is for a healthy crop that is never short of water, under standard conditions. A weak or thirsty crop uses less.
- The Kc values are general FAO values, not values checked for Kairouan.
- ET0 is a model value for a grid of several kilometres.
- A seasonal scenario is built from past years. It is not a forecast.

**Edge cases**

1. **Efficiency unknown.** `cropUseM3` is given. `grossM3` is `null` with `"grossKind": "UNKNOWN"`. This answers the prediction question of chapter 3.
2. **Stale weather.** If MS2 says `stale: true`, the plan is allowed and carries `weatherStale: true`. If MS2 answers 503, there is no plan.



## Planned acceptance checks

## 14. Test plan

"Unit" = the formula tested alone. "Integration" = your service with its database, a token and fake MS1, MS2, MS3. "Demo" = shown live.

| # | Kind | Scenario | Expected |
|---|---|---|---|
| 1 | Unit | Kc 1.15, ET0 6.0, area 5,000, efficiency 0.90 | ETc 6.9 mm; crop use 34.5 m³; gross 38.33 m³ |
| 2 | Unit | Seven such days | 48.3 mm; 241.5 m³; 268.33 m³ |
| 3 | Unit | Same, with 10 mm forecast rain | Volumes unchanged; `forecastRainMm` 10.0 |
| 4 | Unit | Efficiency `null` | `grossM3` is `null`, kind UNKNOWN; crop use still given |
| 5 | Unit | Efficiency 0 or 1.5 from a broken input | 422; no division by zero |
| 6 | Integration | One day without ET0 | 422 `ET0_MISSING`; nothing saved |
| 7 | Integration | MS2 does not answer | 503; nothing saved; no event |
| 8 | Integration | Second user asks a plan for Ahmed's planting | 403 (from MS3); nothing saved |
| 9 | Integration | A plan for 7 days | The event has exactly 7 day lines; their sum equals the total |
| 10 | Integration | Same planting and start date computed again | Same `planId`, `revision` 2, routing key `water.plan.revised` |
| 11 | Integration | RabbitMQ is stopped | 201 for the farmer; the plan has `published = false` |
| 12 | Unit | July scenarios with ET0 175, 186, 201 | Gross 1,118.06; 1,188.33; 1,284.17 m³ |
| 13 | Demo | Raise ET0 in the demo data from 6.0 to 7.0 | Week gross changes from 268.33 to 313.06 m³ |



This table describes the broader acceptance plan. The standalone verification command above runs the calculator, health, weekly persistence and isolated Feign HTTP tests. Teammate-provider verification, real Keycloak configuration, seasonal estimates and event publication remain pending.
