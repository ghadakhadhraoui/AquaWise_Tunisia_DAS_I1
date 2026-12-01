# MS2 Agro-Environment

Implemented locally: Hello, health, temporary farm references, synthetic weather retrieval, persistent farm weather-condition CRUD, explicit evaluation, alerts and notifications. Existing plot-based APIs are retained. Real weather/soil providers, MS1 ownership and authentication remain proposed. The handbook describes the wider future design.

Database ownership is environment_db (MySQL proposed). See [source handbook](../References/02_MS2_Agro_Environment_Student_Handbook.md).


## Current farm weather-condition demonstration — 1 December 2026

This extension is implemented locally on `ms2-envi-and-alerts`, without MS1. Existing plot-based APIs and data are preserved. MS1's contract uses UUID farm/plot identifiers and latitude/longitude; its farm APIs are still proposed. No MS1 code or entity is copied or implemented.

`DemoFarmService` contains two **temporary, non-persistent references**, not managed Farm entities:

| ID | Name / location | Latitude / longitude | Existing fixture plot |
| --- | --- | --- | --- |
| aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1 | Olive Grove — Demo / Kairouan, Tunisia | 35.6781 / 10.0963 | 11111111-1111-4111-8111-111111111111 |
| aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2 | Green Valley — Demo / Béja, Tunisia | 36.7333 / 9.1833 | 22222222-2222-4222-8222-222222222222 |

Names and geographical coordinates are illustrative, not measurements or registered real farms. The lookup is separate from weather retrieval and evaluation and can later be replaced with an MS1 API. Unknown farms return 404. No authentication/ownership integration is claimed.

All paths below start with `/api/v1/environment`, go through the existing Gateway :8080, and use an operation-level Swagger server `/`:

| Method | Path | Purpose / success |
| --- | --- | --- |
| GET | `/farms` | List the two demo references, 200 |
| GET | `/farms/{farmId}/weather` | Read synthetic weather/climate/soil, 200; no evaluation side effect |
| POST | `/farms/{farmId}/conditions` | Create persistent condition, 201 + Location |
| GET | `/farms/{farmId}/conditions` | List this farm's conditions, 200 |
| GET | `/farms/{farmId}/conditions/{id}` | Retrieve saved condition, 200 |
| PUT | `/farms/{farmId}/conditions/{id}` | Update name, metric, comparison, threshold or enabled state, 200 |
| DELETE | `/farms/{farmId}/conditions/{id}` | Delete condition and resolve active alert, 204; retain history |
| POST | `/farms/{farmId}/evaluate` | Evaluate weather, automatically create alerts/notifications; generated/resolved/skippedMissing counts, 200 |
| GET | `/farms/{farmId}/alerts` | This farm's alert history, 200 |

Condition POST/PUT body:
```json
{ "name": "High temperature", "metric": "TEMPERATURE_C", "operator": "GT", "threshold": 35, "enabled": true }
```

PUT can also include the returned `version` to reject stale edits with 409. Responses include persistent `farmId`, the compatibility `plotId`, condition ID, creation/modification timestamps and version. Cross-farm condition reads/updates/deletes return 404. Invalid fields/ranges/operators return 400. Names are required, trimmed and at most 80 characters; thresholds allow at most 3 decimal places.

| Weather metric | Meaning / unit | Threshold range | Olive Grove fixture | Green Valley fixture |
| --- | --- | --- | --- | --- |
| TEMPERATURE_C | Temperature at snapshot time, °C | -20 to 60 | 36.5 | 18.5 |
| DAILY_MAX_TEMPERATURE_C | Daily maximum, °C | -20 to 60 | 38 | 22 |
| DAILY_RAIN_MM | Daily rainfall total, mm/day | 0 to 500 | 24 | 2.5 |
| WIND_SPEED_KMH | Snapshot wind speed, km/h | 0 to 300 | 54 | 14 |
| HUMIDITY_PERCENT | Snapshot relative humidity, % | 0 to 100 | 28 | 62 |
| ET0_MM | Reference evapotranspiration, mm | 0 to 999999 | 4.2 | 3.1 |

Weather day is fixed at 2026-11-30; source is DEMO_WEATHER_FIXTURE and the preserved fetch timestamps are 09:00/10:00 UTC. These are **synthetic fixtures, not live weather or real measurements**. Monthly climate rainfall remains separate and is never used as daily rainfall. Missing values remain unknown and do not trigger or resolve alerts.

Supported comparisons: GT (>), LT (<), GTE (≥), LTE (≤). The farm condition API rejects soil pH and equality; the older plot APIs retain their previous behavior. Evaluation reuses AlertEngine comparisons and temperature threshold validation. Conditions are not embedded in a duplicate Farm entity.

The existing notification APIs accept `farmId` as an optional query filter: GET `/notifications?farmId=...&unread=true`, GET `/notifications/unread-count?farmId=...`, PATCH `/notifications/read-all?farmId=...`. PATCH `/notifications/{id}/read`, DELETE `/notifications/{id}` and PATCH `/alerts/{id}/acknowledge` are preserved. New alerts and notifications persist farmId. Messages include the demo farm, condition, metric, observed value and threshold; records retain trigger/source timestamps. Reading a notification does not resolve its alert.

Existing JPA entities/repositories/service/controller are reused. H2 schema update adds nullable farmId columns without deleting earlier plot records; legacy rows remain available through their previous APIs. `alert_rule`, `environmental_alert` and `environment_notification` persist across restarts at `${user.home}/.aquawise/ms2/environment_db.mv.db`. MySQL environment_db remains a planned deployment choice. A locked rule and unique active-rule key prevent duplicate ongoing alerts, and a unique notification alert ID prevents duplicates. Deleting a condition preserves its alert history and notifications.

Angular loads farm metadata and weather from Gateway; no farm, weather-condition or notification records are hardcoded in Angular. Condition editing retrieves the saved object by ID. After saving or enabling a condition, Angular automatically calls the separate POST /farms/{farmId}/evaluate endpoint, refreshes the lists and unread count, and displays the matching/no-match result. The backend condition CRUD and evaluation endpoints remain separate; Swagger callers can invoke evaluation explicitly. Evaluate Weather is also available for manual rechecks. Farm creation stays with MS1; this weather-condition section remains inside MS2 until it can be embedded in MS1's future form.

### Farm implementation verification

- Maven verify: **22 tests, zero failures/errors** (5 application/HTTP tests, 7 preserved forecast tests, 10 alert/condition persistence and lifecycle tests). This includes temperature/rain/wind/humidity observations, missing temperature, negative temperature thresholds, invalid ranges, farm isolation, disabled conditions and retained history.
- Angular production build passed. The existing component CSS warning remains: 7.40 kB versus a 4 kB warning budget, below the 8 kB error budget. No dependency or budget was changed.
- Real HTTP through Gateway verified farm lookup, distinct daily/monthly rainfall, condition create/read/update, explicit evaluation, automatic alert/notification generation, repeated evaluation without duplicates, cross-farm 404 and invalid metric/range 400 responses.
- Browser Angular verified condition POST, GET-by-ID on edit, PUT, DELETE with confirmation, notification read state, evaluation and farm separation. Swagger browser Try it out verified POST/GET/PUT/DELETE with 201/200/200/204, using Gateway port 8080.
- Restart verification passed: the farm condition, alert, unread notification, read notification and deleted-condition history survived a real MS2 restart. The previous plot rule also remained available. MS1 was not listening on port 8081 during the successful demonstration. Eureka reported MS2 and Gateway UP; all three MS2 Hello paths remained HTTP 200.
- Existing H2 native-enum metric columns restricted the older database to ET0/soil pH. They were converted to VARCHAR(64), preserving the old rule and five prior alerts. Both metric entity fields now explicitly use VARCHAR, so fresh databases accept the new metrics. A backup of the old local database was saved outside the repository before conversion. No database reset, migration framework or new SQL file was introduced.

## Earlier plot-based contract (preserved compatibility APIs)

The following section describes the earlier plot demo. Its former automatic evaluation on GET has been superseded: environmental retrieval is now read-only and evaluation uses POST. The current Angular workspace uses the farm APIs above.

## Current local MS2 alert contract (dev profile)

The default `dev` profile uses Spring Data JPA with file-backed H2. MySQL `environment_db` remains the planned deployment database, not a configured integration. Storage: `${user.home}/.aquawise/ms2/environment_db.mv.db`, outside the repository; override its directory with `AQUAWISE_DATA_DIR`. Existing data is retained on restart. Tests override the URL with isolated in-memory H2.

These are **public local demonstration APIs**, available in the dev profile, for the two synthetic plot UUIDs documented below. MS1 owns real plots; no Farm/Plot entity is duplicated. Authentication and MS1 ownership verification are not implemented, so these APIs must not serve private real-plot data.

All paths below have prefix `/api/v1/environment` and are forwarded unchanged by Gateway :8080 to `lb://ms2-agro-environment`. Angular's proxy forwards this entire prefix to Gateway. Every business operation overrides its Swagger server to `/`; Hello retains the `/api/ms2` server. No teammate route is added.

| Method | Path | Result |
| --- | --- | --- |
| GET | `/plots/{id}` | 200 synthetic environment; read-only; 404 unknown plot |
| POST | `/alert-rules` | 201 rule, with Location header |
| GET | `/alert-rules?plotId=` | 200 rule list; optional plot filter |
| GET | `/alert-rules/{id}` | 200 rule, 404 unknown |
| PUT | `/alert-rules/{id}` | 200 replacement; optional version rejects stale edits with 409 |
| DELETE | `/alert-rules/{id}` | 204; resolves current alert, retains history and notifications |
| POST | `/plots/{plotId}/evaluate` | 200 generated/resolved/skippedMissing counts and demoData |
| GET | `/plots/{plotId}/alerts?status=` | 200 history; optional ACTIVE/ACKNOWLEDGED/RESOLVED filter |
| PATCH | `/alerts/{id}/acknowledge` | 200 acknowledged alert; 409 if already resolved |
| GET | `/notifications?plotId=&unread=false` | 200 notifications; optional filters |
| GET | `/notifications/unread-count?plotId=` | 200 `{ "count": 0 }` (actual database count) |
| PATCH | `/notifications/{id}/read` | 200 notification; repeated calls are idempotent |
| PATCH | `/notifications/read-all?plotId=` | 204; optional plot scope |
| DELETE | `/notifications/{id}` | 204; alert history remains |

Rule POST/PUT body example (demonstration plot 1):
```json
{
  "plotId": "11111111-1111-4111-8111-111111111111",
  "name": "Demo ET0 threshold",
  "metric": "ET0_MM",
  "operator": "GTE",
  "threshold": 4,
  "enabled": true
}
```

PUT accepts the same fields plus the returned `version` for stale-edit protection. Names are trimmed, required and at most 80 characters. Threshold is non-negative, at most 6 integer digits and 3 decimal places; SOIL_PH must be 0–14. Supported metrics: ET0_MM, SOIL_PH. Operators: GT, GTE, LT, LTE, EQ. Invalid bodies/UUIDs/enums return 400; unknown records/plots return 404. A rule cannot change plots. Timestamps are UTC instants.

Evaluation uses fixture ET0 or dataset-fixture pH, with source and observation timestamp preserved. Monthly rainfall is **not daily rainfall** and is not evaluated. Missing observations are skipped, never replaced with zero and never used to resolve an existing alert. With unchanged data, repeated or concurrent evaluations retain one active (or acknowledged) alert and one notification. When the condition becomes false, the alert resolves; a later matching episode creates a new history record. Changing a threshold/operator/metric, disabling or deleting a rule resolves its existing alert with an explicit reason. Notifications remain until explicitly deleted. Reading or deleting a notification does not acknowledge or remove its alert.

Tables: `alert_rule` stores rule configuration/timestamps/version; `environmental_alert` stores rule/condition snapshots, source, observation time, status and lifecycle timestamps; `environment_notification` stores one notification per alert with read state/time. Historical rule IDs are scalar identifiers, with no cascade deletion. A unique nullable active-rule key and rule locking prevent duplicate active episodes; a unique notification alert ID prevents duplicate notifications.

Angular uses the selected plot consistently across Overview, Rules, Alerts and Notifications. Create/edit submits to Gateway, evaluates the selected fixture, then refreshes the lists/count. Refreshing environment is now read-only; use the explicit Evaluate weather action. The bell shows the real unread count for the selected plot. No email, SMS, scheduling, external datasets or real weather provider is implemented.

### Current verification — 30 November 2026

- MS2 Maven verify: 17 tests, zero failures/errors (4 application/HTTP tests, 7 preserved forecast-calculation tests, 6 persistence/lifecycle tests). Tests use in-memory H2, never the local file database.
- Gateway Maven verify passed; Gateway has no automated test class. All 13 alert/notification operations were exercised by real HTTP through port 8080, including 201/200/204, validation 400 and unknown-resource 404 responses.
- Browser Swagger Try it out created, retrieved, updated and deleted a rule with actual 201/200/200/204 responses; every Request URL used Gateway 8080. The final specification documents POST success as 201 and contains 15 implemented operations (Hello, environment lookup, 13 alert/notification operations).
- Angular production build passed with a component CSS warning (7.40 kB versus the existing 4 kB warning budget; below its 8 kB error budget). No dependency or budget change was made.
- Actual Angular browser actions verified create/edit/evaluate, no duplicate active episode on repeated evaluation, acknowledge, mark read/read-all, notification deletion and confirmed rule deletion. The two plot selections use independent data. The unavailable-service state displays an error and retry action.
- File-backed H2 restart verification passed for a saved rule, generated alert, notification and retained history of a deleted rule. `WRITE_DELAY=0` makes local commits write immediately; this corrected the latest-write loss found during a forced-stop check. No database reset or seed-on-start was added.
- Direct Hello :8082, Gateway Hello :8080 and Angular Hello proxy :4200 returned Hello from MS2. Eureka reported MS2 and Gateway UP. The homepage was retained. No teammate microservice was changed.

## Historical implementation notes and proposed production design

The following dated sections record earlier stages; statements about alerts being unimplemented apply to those historical stages, not the current local contract above. Future JWT/ownership/provider workflows remain design only.

## December 2 technical evaluation: MS2 Hello routing

This technical implementation exposes the existing public Hello endpoint through Spring Cloud Gateway. The business APIs, ownership checks, datasets, alerts and notifications below remain PROPOSED / NOT IMPLEMENTED.

Request path: Angular :4200 -> development proxy -> Gateway :8080 -> Eureka-discovered MS2 :8082 -> /hello.
Eureka :8761 supplies the registry; it does not proxy requests. Gateway has one explicit route: /api/ms2/hello -> lb://ms2-agro-environment, with SetPath rewriting to /hello. No other module route is configured.
Angular keeps requesting /api/ms2/hello. Only its MS2 proxy target changes; the other five modules retain their existing proxy entries.

Start each command in a separate CMD terminal from the repository root, using JDK 17:

```cmd
mvnw.cmd -f Infrastructure/eureka-server/pom.xml spring-boot:run
mvnw.cmd -f Backend/agro-environment-service/pom.xml spring-boot:run
mvnw.cmd -f Infrastructure/gateway/pom.xml spring-boot:run
```

Then run npm ci (first installation) and npm start from Frontend. Allow Eureka registration and Gateway registry-cache time before checking MS2 on the dashboard.
Use normal MS2 startup: the hello-demo profile disables Eureka and must not be enabled for this evaluation.
The existing root build does not include Gateway; build it separately with mvnw.cmd -f Infrastructure/gateway/pom.xml clean verify.

| Check | Expected result |
| --- | --- |
| http://localhost:8082/hello | Hello from MS2 |
| http://localhost:8080/api/ms2/hello | Hello from MS2 |
| http://localhost:4200/api/ms2/hello | Hello from MS2, through Angular proxy and Gateway |
| http://localhost:8761/ | MS2-AGRO-ENVIRONMENT and GATEWAY registered as UP |

Port 8080 must be free before Gateway starts. Oracle TNSLSNR.EXE occupied it during the initial inspection; do not stop unrelated processes without approval. For isolated verification, Gateway can be started with a temporary server.port override without changing the saved port. Angular's saved proxy still targets 8080.
Verified on 30 November 2026 with Java 17: Gateway build, existing MS2 health test and Angular production build passed. Live checks passed on the configured ports: direct MS2 Hello (8082), MS2 and Gateway UP in Eureka (8761), Gateway Hello with discovery and path rewriting (8080), and the Angular development-proxy response (4200). Other module paths and /api/ms2/alerts returned 404 at Gateway. Stopping MS2 produced a failure response through Gateway and Angular proxy, as required for the existing dashboard OFFLINE handling. No business API was tested or implemented. Verification processes were stopped afterwards.

## Centralized Swagger/OpenAPI for the MS2 technical evaluation

MS2 uses springdoc-openapi-starter-webmvc-api 3.0.3 to generate /v3/api-docs from its actual controller. Gateway uses springdoc-openapi-starter-webflux-ui 3.0.3 to host one Swagger UI with a named MS2 entry. Java 17, Spring Boot 4.0.9 and Spring Cloud 2025.1.4 are unchanged.
The existing MS2 Hello route is preserved. A separate MS2 documentation route strips /api/ms2 from /api/ms2/v3/api-docs and discovers the same service via lb://ms2-agro-environment. There are no other module routes.

| Access | URL |
| --- | --- |
| Direct specification | http://localhost:8082/v3/api-docs |
| Specification through Gateway | http://localhost:8080/api/ms2/v3/api-docs |
| Centralized Swagger UI | http://localhost:8080/swagger-ui.html |
| Swagger execution target | http://localhost:8080/api/ms2/hello |

In Swagger UI, select MS2 - Agro-Environment, expand GET /hello, click Try it out and Execute. The request must use Gateway port 8080, not the direct MS2 port 8082. A 200 response must contain Hello from MS2.

Configuration explanation:
- springdoc.paths-to-match=/hello,/api/v1/environment/plots/** includes the implemented Hello and environment operations.
- server.forward-headers-strategy=framework makes MS2 respect Gateway's external host, port and path prefix when generating the OpenAPI server URL.
- spring.cloud.gateway.server.webflux.trusted-proxies enables Gateway's forwarded-header handling for local proxy identities only; do not broaden it for deployment without review.
- springdoc.swagger-ui.urls[0].name labels the MS2 API; urls[0].url selects the Gateway-served specification. Another module can later add its own named entry and route.
- springdoc.swagger-ui.disable-swagger-default-url=true removes the unrelated default Swagger example.

Startup commands remain those above: Eureka first, then normal MS2 startup, Gateway, and Angular. Build Gateway separately with mvnw.cmd -f Infrastructure/gateway/pom.xml clean verify; build/test MS2 with mvnw.cmd -f Backend/agro-environment-service/pom.xml clean verify. The Swagger integration needs no configuration class or database. The separate fixture-only environment endpoint is described below.
Only implemented controller methods appear in Swagger. The fixture environment GET is implemented; real integrations and the other handwritten business paths remain proposed. The alert calculator remains unwired. Angular's existing MS2 proxy and interface are preserved.

### Historical Hello-only Swagger verification - 30 November 2026

- MS2 and Gateway Maven clean verify: PASS; MS2 ran eight tests with zero failures/errors. Gateway has no automated test class; its routing/UI checks were live verification.
- Eureka registration: MS2-AGRO-ENVIRONMENT and GATEWAY both UP.
- Direct MS2 Hello, Gateway Hello and Angular MS2 proxy: HTTP 200 with Hello from MS2.
- Direct /v3/api-docs and Gateway /api/ms2/v3/api-docs: HTTP 200, OpenAPI 3.1 JSON containing only the /hello application path.
- Direct specification server: http://localhost:8082. Gateway-served specification server: http://localhost:8080/api/ms2.
- Centralized Swagger UI: MS2 - Agro-Environment selected; its definition URL is /api/ms2/v3/api-docs.
- Actual browser Execute action: Request URL http://localhost:8080/api/ms2/hello, server response 200 and body Hello from MS2. It did not execute directly against port 8082.
- Eureka, MS2, Gateway and Angular were left running for personal verification. No planned business endpoint, additional microservice route or notification UI was added.

## Implemented environmental fixture lookup

GET /api/v1/environment/plots/{id} returns an EnvironmentResponse with plotId, demoData=true, notice, weatherSnapshot, climateSummary and soilObservation. Controller delegates to EnvironmentService, which looks up an immutable map and throws HTTP 404 for an unknown UUID. No environmental values are fabricated for unknown plots.

| Fixture UUID | ET0 (mm) | Monthly rain (mm) | Texture | pH |
| --- | --- | --- | --- | --- |
| 11111111-1111-4111-8111-111111111111 | 4.2 | 35.0 | MEDIUM | 7.2 |
| 22222222-2222-4222-8222-222222222222 | 3.1 | 48.0 | LIGHT | 6.8 |

Every value, identifier, source and timestamp is an artificial fixture. Weather provider is DEMO_WEATHER_FIXTURE with fetchedAt 2026-11-30T09:00:00Z or 2026-11-30T10:00:00Z. Climate source is DEMO_CLIMATE_FIXTURE with month 11 and sourceTimestamp 2026-11-01T00:00:00Z. Soil source is DEMO_DATASET_FIXTURE with sourceTimestamp 2026-11-15T00:00:00Z or 2026-11-16T00:00:00Z. These are not measurements, live forecasts or a real dataset integration.
The endpoint serves only these public synthetic records. It does not call MS1 or verify ownership and must not serve private real-plot data without the planned authentication and ownership integration. No manual soil-submission endpoint is added.

Direct URLs start with http://localhost:8082/api/v1/environment/plots/ and Gateway URLs with http://localhost:8080/api/v1/environment/plots/, followed by either fixture UUID. Gateway matches GET on this path and forwards it unchanged to lb://ms2-agro-environment.
The controller's operation-level Swagger server is /, overriding the /api/ms2 prefix used for Hello. Therefore Swagger executes environment retrieval through Gateway's canonical path while preserving existing Hello execution. No OpenAPI configuration class is needed.
An unknown valid UUID, such as 33333333-3333-4333-8333-333333333333, returns HTTP 404 without environmental components. Invalid UUID syntax returns HTTP 400 through Spring parameter conversion. The demonstration uses no database, external provider, scheduler or Angular environment UI.

### Environmental fixture verification - 30 November 2026

- MS2 and Gateway clean verify builds passed. MS2 ran ten tests: health, both-fixture retrieval, unknown-plot rejection and the seven existing alert-calculation tests; zero failures/errors.
- Both exact fixture UUIDs returned HTTP 200 directly on 8082 and through Gateway on 8080. Responses retained their distinct values, demoData=true, synthetic-data notice, source labels and fixed timestamps.
- Unknown UUID 33333333-3333-4333-8333-333333333333 returned HTTP 404 directly and through Gateway, with no environmental components.
- Direct and Gateway OpenAPI JSON listed exactly /hello and /api/v1/environment/plots/{id}. The environment operation's server override was /.
- Actual Swagger browser Execute actions for both UUIDs returned HTTP 200, using http://localhost:8080/api/v1/environment/plots/<UUID>, not port 8082 or an extra /api/ms2 prefix.
- Direct Hello, Gateway Hello and Angular's existing Hello proxy still returned Hello from MS2. Eureka showed MS2 and Gateway UP. Applications were left running.

## 7. API contract

The environment GET has a public synthetic-fixture implementation only. Other endpoints and production ownership/JWT/provider behavior remain PROPOSED and unimplemented.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `GET /api/v1/environment/plots/{id}` | Implemented demo weather, climate and soil response for two fixed UUIDs | Browser and Swagger; Angular/MS3 integration is planned | 200 | 400 invalid UUID, 404 unknown demo plot |
| `GET /api/v1/climate/historical?lat=&lon=&from=&to=` | Monthly low, typical, high of past years | Front end, MS4 | 200 | 400, 401, 503 |
| `GET /internal/weather/daily?lat=&lon=&from=&to=` | Daily ET0, rain, temperature for a list of days | MS4, MS6 | 200 | 400, 401, 503 |

Notes:

- `GET /internal/weather/daily` is a small addition to v1 (file 00, section 7). v1 says MS4 gets ET0 from MS2 but names no endpoint for it.
- In the planned real-data implementation, plot-scoped environment and alert requests would ask MS1 for ownership and coordinates first. The public fixture lookup performs no MS1 call and returns no private real-plot data. The two place paths (`lat`, `lon`) hold public grid data; any logged-in user may read them.

**Exchange 1: daily weather for MS4** (ILLUSTRATIVE / NOT EXECUTED)

```
GET /internal/weather/daily?lat=35.68&lon=10.10&from=2027-07-05&to=2027-07-11
Authorization: Bearer <Ahmed's token, forwarded by MS4>
```

```
200 OK

{ "latitude": 35.68, "longitude": 10.10,
  "provider": "Open-Meteo", "fetchedAt": "2027-07-04T18:02:00Z",
  "stale": false, "demoData": false,
  "days": [
    { "date": "2027-07-05", "et0Mm": 6.0, "rainMm": 0.0, "temperatureC": 29.5, "dataKind": "FORECAST" },
    { "date": "2027-07-06", "et0Mm": 6.0, "rainMm": 0.0, "temperatureC": 30.1, "dataKind": "FORECAST" }
  ] }
```

(The real answer has one line per day asked.) If one day has no ET0, that day has `"et0Mm": null`. MS2 does not fill the hole.

**Exchange 2: read dataset soil context** (PROPOSED / NOT EXECUTED)

The farmer reads GET /api/v1/environment/plots/{plotId}. MS2 first verifies ownership and obtains the coordinates from MS1, then looks up the selected dataset. No farmer-entered pH, texture or soil-upload body is accepted by this design.

If the dataset is unconfigured or does not cover the location, the proposed environment response keeps ph and texture null, labels the missing information UNKNOWN and explains the missing source/coverage. Available records retain datasetName, version, sourceRecordId and resolution metadata. A dataset value is never invented to complete a response.

> Superseded: PUT /api/v1/environment/plots/{plotId}/soil belonged to the earlier manual-entry proposal. It is not part of the current proposed API and is not implemented.

**The call MS2 makes to the provider** (ILLUSTRATIVE; the parameter names are VERIFIED on the Open-Meteo pages):

```
https://api.open-meteo.com/v1/forecast?latitude=35.68&longitude=10.10
  &daily=et0_fao_evapotranspiration,precipitation_sum&timezone=Africa%2FTunis&forecast_days=7
https://archive-api.open-meteo.com/v1/archive?latitude=35.68&longitude=10.10
  &start_date=2017-01-01&end_date=2026-12-31
  &daily=et0_fao_evapotranspiration,precipitation_sum&timezone=Africa%2FTunis
```


## 9. Events (asynchronous messages)

**MS2 does not publish and does not consume any event in the MVP.**

Why: MS3 and MS4 need the weather **before** they can answer the farmer. They must wait. That is a job for REST. Nothing in MS2 "happens" that others must hear about later.



## Data and rules

## 10. Business logic

**Rule 1: every value keeps its source.** Provider, fetch time, unit and label are saved with each number.

**Rule 2: stale and outage.** ASSUMED limit: 24 hours.

| Situation | MS2 answers |
|---|---|
| Snapshot fetched less than 24 hours ago | The snapshot, `stale: false` |
| Provider down, snapshot younger than 24 hours | The snapshot, `stale: true` |
| Provider down, no snapshot or an older one | 503 with code `WEATHER_UNAVAILABLE` |
| Demo mode | The saved demo file, `demoData: true` |

This answers the prediction question of chapter 3: after two days of outage, MS2 answers 503. MS4 then creates no plan.

**Rule 3: no invented values.** A missing day stays `null`. A missing pH stays `null`.

**Rule 4: private soil.** Read dataset-derived context for a plot only after MS1 confirms ownership. No farmer-facing soil write endpoint is planned.

**Rule 5: low, typical, high (ASSUMED simple rule).** Take the last 10 full years. For one calendar month, add the daily ET0 of each year: you get 10 monthly totals. Sort them. **Low** = the second smallest. **Typical** = the middle (the mean of the 5th and 6th). **High** = the second largest.

**Worked example (TEACHING EXAMPLE).** July totals of 10 years, sorted, in mm:

`170, 175, 180, 183, 185, 187, 190, 196, 201, 205`

- Low = 175. Typical = (185 + 187) ÷ 2 = 186. High = 201.

**What this does NOT prove.** It does not say what next July will be. It says what past Julys were, on a grid of about 11 to 25 km. That is why the label is SCENARIO.

**Edge cases**

1. Fewer than 10 years available: use what exists, save `fromYear` and `toYear`, and say it in the answer.
2. The newest days are missing in the historical data: it has a delay of about 5 days (VERIFIED). Do not treat this as an outage.



## Planned acceptance checks

## 14. Test plan

"Unit" = one rule tested alone. "Integration" = your service with its database, a token and a fake MS1 or fake provider. "Demo" = shown live.

| # | Kind | Scenario | Expected |
|---|---|---|---|
| 1 | Integration | Owner reads the environment of his plot | 200 with weather, provider, `fetchedAt` |
| 2 | Integration | Second user reads the same plot | 403; no soil in the answer |
| 3 | Unit | Dataset record has no pH or the location is uncovered | ph remains null with UNKNOWN and a missing-data explanation |
| 4 | Unit | Dataset contains invalid pH or unsupported units | Reject the invalid source value; return unknown soil information, not an invented correction |
| 5 | Integration | Provider times out; snapshot 3 hours old | 200, `stale: true` |
| 6 | Integration | Provider times out; snapshot 30 hours old | 503 `WEATHER_UNAVAILABLE` |
| 7 | Unit | One forecast day has no ET0 | That day has `et0Mm: null`; no average is inserted |
| 8 | Unit | The ten July totals of chapter 10 | Low 175, typical 186, high 201 |
| 9 | Integration | MS1 does not answer | 503; no private plot soil context is returned |
| 10 | Unit | `from` after `to`, or latitude 120 | 400 |
| 11 | Demo | Demo mode on | Answer has `demoData: true` and the screen says "demo data" |



These business acceptance checks are NOT EXECUTED. See [actual verification](../VERIFICATION.md) and [contract decisions](../REFERENCE-DECISIONS.md). Proposed failure responses include 503 for unavailable required dependencies. A denied owner check propagates 403. Java callers forward the validated user JWT.

## UML response view

EnvironmentContext is the proposed diagram response view. The current demo implements a nested EnvironmentService.EnvironmentResponse record containing WeatherSnapshot, ClimateSummary and SoilObservation. These plain Java records have no persistence table. Real providers, dataset and optional soil-map inputs remain proposed.

## Alert calculation foundation (30 November 2026)

A plain Java AlertEngine and AlertType now implement calculation only, with no Spring bean or runtime wiring. They do not expose business endpoints, save rules, create persisted notifications or send notifications.
The evaluator checks high temperature and heavy rainfall against inclusive thresholds over a seven-day forecast horizon. The dry-weather check requires the next N consecutive days (2-7) to have rainfall below the cutoff, initially 1 mm/day, matching the archived prototype. It does not scan for later dry spells.
Missing dates or rainfall do not create dry-weather notices; missing values remain unknown. An empty match list must not be presented as proof that conditions are safe. Inputs are forecast values, never claimed measurements.
Seven unit tests passed using artificial temperature/rainfall fixtures: threshold boundaries, invalid thresholds, consecutive dates, missing/negative rain, cutoff behavior, forecast horizon and unchanged input data.
Run these tests from the project root with mvnw.cmd -f Backend/agro-environment-service/pom.xml -Dtest=AlertEngineTest test.
Authentication, MS1 ownership checks, weather-provider calls, rule storage, deduplication, scheduling, alert/read APIs and Angular notification UI remain unimplemented. The existing Hello, Eureka and Gateway demonstration is unchanged by this calculation code.

## Planned production alert-rule and notification extension

The current dev implementation above supports ET0/soil-pH alerts. The full production forecast/ownership extension remains planned. The canonical [updated MS2 handbook](../References/02_MS2_Agro_Environment_Student_Handbook.md#environmental-alerts-and-notifications-design-extension) now includes the planned POST/GET/PUT/DELETE rule endpoints, GET plot alerts and PATCH read endpoint, request validation, proposed tables, ownership, provider and Angular workflow. This implementation is provided on ms2-envi-and-alerts; production ownership/provider behavior is not implemented.
