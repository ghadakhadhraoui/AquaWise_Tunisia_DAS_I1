# MS2 — Agro-Environment — Student Handbook

## 1. Cover

| | |
|---|---|
| Service | MS2 "Agro-Environment" |
| Owner | Ghada Khadhraoui (MS2) |
| Technology | Java and Spring Boot (use the versions of the course workshops) |
| Own database | `environment_db` (PROPOSED: MySQL. The official deck lists H2 and MySQL.) |
| Status | **Only GET /hello is implemented for evaluation. Environmental alerts and notifications are planned, professor-approved according to the team; no business functionality is included in this submission.** |
| Source | Team proposal v1; official mini-project presentation and module sheet |
| Design correction | 20 November 2026: dataset-sourced soil; no manual submission |
| Read together with | `00_AquaWise_Shared_Integration_Rules.md` |

> **Today I can do:** Open the Open-Meteo documentation page in a browser. Find the two daily values `et0_fao_evapotranspiration` and `precipitation_sum`. Write down their units.

> **No one should modify this contract without notifying:** Students 3, 4 and 6 (they read your data) and Student 1 (you call the access check).

Status words (VERIFIED, PROPOSED, ASSUMED, TEACHING EXAMPLE and others) are explained at the top of file 00.

## 2. Simple explanation

**The farmer's problem.** Ahmed's crops lose water every day. How much depends on the weather. The soil also matters for the choice of a crop. Ahmed has no weather station and often no soil test.

**What we build.** MS2 is planned to manage weather forecasts, historical climate information, soil datasets and sourced environmental monitoring. It keeps provenance and adds farmer-owned environmental alerts and notifications. The following existing environment functions remain planned:

1. **Weather** for the next days (a forecast).
2. **Historical climate**: what past years looked like, month by month.
3. **Soil**: information retrieved from a selected dataset using plot coordinates, with source/version and spatial coverage. Dataset selection and integration are pending; farmers do not enter soil values.
4. **Alerts and notifications**: high forecast temperature, heavy forecast rainfall and prolonged forecast dry weather. See the design extension below.

**Why this service exists.** MS3 and MS4 need these facts. If each of them called the weather provider alone, they would get different numbers at different times. With MS2 there is one copy, with one timestamp.

**What the farmer sees.** A page for the plot: weather with "source: Open-Meteo, fetched at 18:02", dataset-derived soil information with its source and coverage, and "unknown" where nothing is known.

**Three words you must not mix.**

| Word | Meaning | Label |
|---|---|---|
| Forecast | What a provider predicts for the next days | FORECAST |
| Historical climate | What happened in past years | SCENARIO when used for the future |
| Soil dataset information | What the selected dataset provides for the location | Preserve source classification; ESTIMATED for model-derived values, UNKNOWN when unavailable |

## 3. Story of Ahmed

All values here are a TEACHING EXAMPLE of planned functionality, NOT IMPLEMENTED. MS2 currently has no implemented business database or Open-Meteo integration.

1. **Input.** Ahmed opens the environment page of Plot A.
2. **Action.** MS2 asks MS1: "May this user use Plot A? Where is it?" MS1 answers yes: latitude 35.68, longitude 10.10, from the farm.
3. **Action.** MS2 looks in its database. It has no snapshot for this place from today. So it calls Open-Meteo.
4. **Result.** Open-Meteo gives 7 days. For 5 July: ET0 6.0 mm, rain 0.0 mm. MS2 saves them with `provider = Open-Meteo` and `fetchedAt = 2027-07-04T18:02:00Z`.
5. **Result.** The page shows the 7 days, label FORECAST, with source and time. Soil shows "unknown".
6. **Planned action.** MS2 uses the coordinates returned by MS1 to find the matching soil dataset record. Ahmed does not submit pH or texture.
7. **Planned result.** The page shows available dataset values and their source, version and spatial resolution. Until a dataset is selected and matched, soil fields remain null with UNKNOWN. Dataset estimates are not presented as measurements taken on the farm.
8. **Next day.** Open-Meteo does not answer. MS2 has the snapshot from 18:02 yesterday. It is younger than 24 hours. MS2 gives it with `"stale": true`.

Tiny prediction question: two days later the provider is still down. What does MS2 answer when MS4 asks for ET0? (Answer in chapter 10.)

## 4. What you must learn first

**Why this chapter?** You cannot build a house before you know what a brick is. Here are the bricks. Read one line at a time.

| Word | Plain meaning | Tiny example with Ahmed |
|---|---|---|
| HTTP | The way two programs talk on a network. One asks, one answers. | The web page asks. Your service answers. |
| Request / Response | The question and the answer. | "Give me Plot A" / "Here is Plot A". |
| REST | A simple style for HTTP. Each thing has an address. | `/api/v1/plots/123` is the address of one plot. |
| GET, POST, PUT, PATCH | The action. GET reads. POST creates. PUT replaces. PATCH changes a part. | POST creates a new plot. |
| JSON | Text with names and values. | `{"areaM2": 5000}` |
| Status code | A number that says how it went. | 200 good, 404 not found, 403 not yours. |
| Endpoint | One address plus one action. | `GET /api/v1/plots/{plotId}` |
| Java class | A piece of Java code with a name. | `Plot` |
| Spring Boot | A tool that starts a Java web program for you. | You write the rules. Spring does the plumbing. |
| Controller | The class that receives HTTP requests. | The front desk. |
| Service (class) | The class that holds the rules. | The person who decides. |
| Repository | The class that talks to the database. | The archive clerk. |
| Entity | A Java class saved as one table row. | One plot = one row. |
| DTO | A small class for the JSON that goes in or out. | The form Ahmed fills in. |
| Database, table, SQL | Where data is kept; a grid of rows; the language to ask for rows. | A table `plot` with one row per plot. |
| JPA | A Java tool that turns entities into table rows. | You save a `Plot`; JPA writes the row. |
| JWT | A signed text that proves who the user is. | Ahmed's badge. It contains his ID, called `sub`. |
| Keycloak | The program that checks passwords and gives the JWT. | The guard at the door who gives the badge. |
| Gateway | The single door for all requests from the web page. | One door, many rooms. |
| Eureka | A phone book of running services. | "Where is MS1 now?" |
| Config Server | One place for settings. | The team changes a setting once. |
| Swagger / OpenAPI | A web page that lists your endpoints and lets you try them. | Your service's menu. |
| Feign (OpenFeign) | A tool to call another service with a small Java interface. | Your service phones MS1. |
| RabbitMQ | A post office for messages between services. | "A plan was created." |
| Docker, Docker Compose | A box that runs a program the same way on every laptop; a file that starts many boxes. | One command starts the whole project. |

**Learning ladder**

| Level | Learn this | Where |
|---|---|---|
| 1. Essentials (must) | HTTP, JSON, status codes; Controller, Service, Repository, Entity, DTO; one database table; JWT idea | Course chapter 2 and Workshop 1 (REST and Swagger). Spring guide: https://spring.io/guides/gs/rest-service |
| 2. Helpful | Eureka, Gateway, OpenFeign, validation, tests | Workshops 2, 3 and 4 in the module sheet. OpenFeign: https://docs.spring.io/spring-cloud-openfeign/reference/spring-cloud-openfeign.html |
| 3. Optional | RabbitMQ details, Keycloak settings, Docker networks | Workshops 6, 9 and 10. RabbitMQ: https://www.rabbitmq.com/docs/reliability . JWT: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html |

The course allows AI assistants, but the module sheet says you must check the answers and be able to explain your choices in the defense (VERIFIED). So read, then say it in your own words.

## 5. In scope, out of scope, and what NOT to do

**In scope**

- Call the weather provider. Save snapshots with provider, time and units.
- Build monthly summaries of past years: low, typical, high.
- Retrieve soil information from a selected dataset and protect plot-specific context with an ownership check.
- Dataset selection, spatial matching, units and provenance must be documented before implementation; no specific soil provider is assumed.
- Planned environmental alert rules, forecast evaluation and private in-app notifications (design extension below).

**Out of scope**

- Farms, plots, owners (MS1). MS2 asks MS1.
- Crop checks (MS3). MS2 gives facts, not opinions about crops.
- Any water volume (MS4).
- A six-month weather forecast. MS2 has past years, not the future.

**What NOT to do. Each line would damage a teammate's work.**

| Do not | Why it hurts |
|---|---|
| Multiply ET0 by a crop number | That is ETc. Only MS4 (Student 4) computes it. |
| Return a pH when the dataset has no valid matching value | MS3 (Student 3) would give a false PASS or WARNING. Return `null` and UNKNOWN. |
| Fill a missing forecast day with an average | MS4 would build a plan on an invented number. |
| Show soil of a plot without asking MS1 | Soil is private. Another farmer could read it. |
| Change `et0Mm` to `et0` or to another unit | MS4 reads `et0Mm` in millimetres. |
| Treat an unselected dataset as an available source | Dataset selection and coverage are unverified. Farm creation must not depend on invented soil information. |

## 6. Data model and ownership

MS2 proposes four environment tables plus alert_rule and environmental_alert described in the design extension. All are proposed; no database implementation is included in the Hello submission.

**Table `weather_snapshot`** (public grid data, no owner)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID of the row |
| `latitude`, `longitude` | decimal | yes | Place, rounded to 2 decimals (ASSUMED) so that near plots share a copy |
| `date` | local date | yes | The day, zone `Africa/Tunis` |
| `et0Mm` | decimal | no | Reference evapotranspiration of the day, mm. `null` if the provider gave none |
| `rainMm` | decimal | no | Rain of the day, mm |
| `temperatureC` | decimal | no | Mean temperature of the day |
| `dataKind` | FORECAST or ESTIMATED | yes | FORECAST for coming days. ESTIMATED for past days (the provider's model, not a station) |
| `provider` | text | yes | For example `Open-Meteo` |
| `fetchedAt` | UTC time | yes | When MS2 got it |
| `demoData` | true/false | yes | True for a saved demo file |

**Table `climate_historical_summary`** (public grid data, no owner)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `latitude`, `longitude` | decimal | yes | Place, rounded |
| `month` | 1 to 12 | yes | Calendar month |
| `et0LowMm`, `et0TypicalMm`, `et0HighMm` | decimal | yes | Monthly ET0 totals of past years (rule in chapter 10) |
| `rainLowMm`, `rainTypicalMm`, `rainHighMm` | decimal | yes | Same for rain |
| `temperatureTypicalC` | decimal | yes | Typical mean temperature of the month |
| `fromYear`, `toYear` | number | yes | Which years were used |
| `provider`, `computedAt` | text, UTC time | yes | Source and time |

**Table `soil_observation`** (proposed plot-associated dataset record)

The existing conceptual name SoilObservation is retained for continuity. Its values come from a dataset, not from farmer submission.

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | Local record ID |
| `plotId` | UUID | yes | External MS1 plot reference, no cross-service foreign key |
| `ownerSub` | text | yes | Verified plot owner; never provided as soil input |
| `ph`, `texture` | decimal, SoilTexture | no | Valid dataset values after documented unit/category mapping; null when unavailable |
| `datasetName` | text | yes for an available record | Source identity; no dataset has yet been selected |
| `datasetVersion`, `sourceRecordId` | text | no | Available source version and record identifier |
| `datasetDate` | local date | no | Source date if supplied by the dataset |
| `spatialResolutionNote` | text | no | Published grid resolution or coverage; do not imply plot-level measurement |
| `fetchedAt` | UTC time | yes | Retrieval/import time |
| `dataKind` | provenance label | yes | Follow source metadata; ESTIMATED for model-derived values, UNKNOWN when unavailable |

**Table `soil_map_estimate`** remains an optional dataset-lookup variant, with `plotId`, `ph`, `texture`, `provider` and `fetchedAt`. It does not introduce manual entry or a confirmed external provider. Its necessity will be reviewed when the actual dataset is selected.

**Data dictionary rules**

- Unknown is `null`. Never 0. A pH of 0 would be a real, absurd value.
- Dataset values are not certified on-farm measurements. Preserve the source, version, spatial coverage and uncertainty; no dataset is currently integrated.
- Honest resolution: a weather value is for a grid cell of several kilometres (about 11 to 25 km for the historical data, VERIFIED). It is not the weather on the plot.

## 7. API contract

All endpoints are PROPOSED. They do not exist in a repository yet. All need a JWT.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `GET /api/v1/environment/plots/{plotId}` | Soil, weather and climate summary of one plot, with sources and missing fields | Front end, MS3 | 200 | 401, 403, 404, 503 |
| `GET /api/v1/climate/historical?lat=&lon=&from=&to=` | Monthly low, typical, high of past years | Front end, MS4 | 200 | 400, 401, 503 |
| `GET /internal/weather/daily?lat=&lon=&from=&to=` | Daily ET0, rain, temperature for a list of days | MS4, MS6 | 200 | 400, 401, 503 |

Notes:

- `GET /internal/weather/daily` is a small addition to v1 (file 00, section 7). v1 says MS4 gets ET0 from MS2 but names no endpoint for it.
- Plot-scoped environment and alert requests ask MS1 for ownership and coordinates first. The two place paths (`lat`, `lon`) hold public grid data; any logged-in user may read them.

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

## 8. Request flow

```mermaid
sequenceDiagram
    participant B as Browser
    participant G as Gateway
    participant M2 as MS2
    participant M1 as MS1
    participant D as environment_db
    participant O as Open-Meteo
    B->>G: GET /api/v1/environment/plots/{id} + token
    G->>M2: same request + token
    M2->>M2: check token signature
    M2->>M1: GET /internal/plots/{id}/access + same token
    M1-->>M2: allowed, latitude, longitude
    M2->>D: fresh snapshot for this place?
    alt no fresh snapshot
        M2->>O: HTTPS request (no user data)
        O-->>M2: daily values
        M2->>D: save with provider and fetchedAt
    end
    M2->>D: look up dataset soil for the verified coordinates
    M2-->>B: weather + soil + missing fields
```

Every arrow:

| Sender → receiver | What is sent | Why | If it fails |
|---|---|---|---|
| Browser → Gateway → MS2 | Request and token | The Gateway is the only door | 503 if MS2 is down |
| MS2 → MS1 | Plot ID and the user's token | Soil is private; MS2 also needs the place | MS2 answers 503. It returns no private plot context |
| MS2 → Open-Meteo | Latitude, longitude, dates. No name, no token | To get ET0 and rain | Saved copy younger than 24 hours with `stale: true`; else 503 |
| MS3, MS4, MS6 → MS2 | Plot ID or place, and the user's token | They need facts with one timestamp | See file 00, section 3 |

**Where the place comes from.** MS2 never asks the farmer for latitude and longitude. MS1 gives them in the access answer.

**Timeouts (ASSUMED).** 3 seconds to connect, 5 seconds to read, for MS1 and for the provider.

## 9. Events (asynchronous messages)

**MS2 does not publish and does not consume any event in the MVP.**

Why: MS3 and MS4 need the weather **before** they can answer the farmer. They must wait. That is a job for REST. Weather context is read synchronously. The alert extension stores private in-app notifications for Angular to retrieve; no RabbitMQ alert event is part of this evaluation design.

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

## 11. Proposed project layout

All paths are PROPOSED. They are not paths of an existing repository.

```
ms2-agro-environment/
  pom.xml                      # list of libraries (use the workshop versions)
  Dockerfile                   # how to build the box for this service
  src/main/java/tn/esprit/aquawise/environment/
    controller/                # receives HTTP requests, returns status codes
    dto/                       # JSON shapes that go in and out, with validation
    service/                   # the business rules; no HTTP here
    repository/                # reads and writes ONLY environment_db
    entity/                    # Java classes saved as table rows
    client/                    # small interfaces to call other services
    messaging/                 # event publisher or consumer (only if chapter 9 says so)
    config/                    # security, clients, settings
  src/main/resources/
    application.yml            # name of the service, link to Config Server
  src/test/java/tn/esprit/aquawise/environment/   # tests
```

| Folder | One rule |
|---|---|
| `controller` | No business rule here. It only receives, calls the service class, and answers. |
| `service` | All rules live here. It can be tested without HTTP. |
| `repository` | It touches only your own database. |
| `dto` | Never send an entity as JSON. Use a DTO. |
| `client` | One interface per service you call. It forwards the user's token. |
| `config` | The owner ID comes from the token here, nowhere else. |

## 12. Design tasks to do NOW (before approval)

The official deck says: **"No development before the design is approved."** (VERIFIED). The module sheet says Session 4 needs: an architecture diagram, task allocation, a schedule, and instructor approval. The deliverable is the team Git repository with the project documentation (VERIFIED).

So before approval you write and draw. You do not build features. A `GET /hello` is allowed only if the professor says so (reported by the team, NOT VERIFIED).

| # | Task | You produce | Done when |
|---|---|---|---|
| 1 | Read this handbook and file 00. | Your own half-page summary. | You can say chapter 2 without reading. |
| 2 | Draw your service alone: who calls you, whom you call. | One small diagram (copy chapter 8). | It matches file 00, section 2. |
| 3 | Write your data dictionary. | The table of chapter 6, checked by you. | Each field has a type, a unit and "required or optional". |
| 4 | Write your endpoint contracts. | The table of chapter 7 plus two JSON examples. | The owners of the services that call you have read it. |
| 5 | Write your acceptance tests in words. | The table of chapter 14. | Each test has one expected result. |
| 6 | Team review. | A list of questions and changes. | The team accepts or changes the contract. |
| 7 | Put all of it in the team repository as documents. | Markdown files and the diagram. | The professor can read them in Session 4. |

For MS2, show Students 3, 4 and 6 the JSON of chapter 7 first. Agree with them what `null` means in each field.

## 13. Implementation steps AFTER approval

Start this chapter only after the design is approved. Each step is small. Write down the **real** output you see. Never copy an "expected" output into a report as if it happened.

| # | You start with | Small action | Evidence you should see | If it fails |
|---|---|---|---|---|
| 1 | A laptop | Install the tools of the workshops: Java, Git, Docker, an editor. | `java -version` prints a version. | Use the version of the workshops. Ask the team. |
| 2 | The workshop versions of Spring Boot and Spring Cloud | Create an empty Spring Boot project named `ms2-agro-environment`. Add: web, validation, JPA, database driver, Eureka client, Config client, security resource server, Swagger. | The project starts and prints "Started". | Read the first error line. Most often two versions do not match. |
| 3 | The empty project | Add `GET /hello` that returns a short text. | The browser shows the text. | Check the port and the controller annotation. |
| 4 | A running database | Connect to your own database `environment_db`. | The service starts without a database error. | Check the address, the user and the password. |
| 5 | Chapter 6 | Write the first entity and its repository. | A test saves one row and reads it back. | Compare field names with chapter 6. |
| 6 | Chapter 7 | Write the first endpoint with a DTO and validation. | 201 for good JSON, 400 for bad JSON. | Check the validation annotations on the DTO. |
| 7 | A JWT from Keycloak | Protect the endpoints. Read `ownerSub` from the token. | No token gives 401. Another user gives 403. | Check the issuer address (file 00, section 5.4, and the JWT guide). |
| 8 | Eureka and Config Server running | Register the service. Read settings from Config Server. | The service appears on the Eureka page. | Check the service name and the Config Server address. |
| 9 | The Gateway | Add your routes from file 00, section 6. | The same request works through the Gateway. | Check the path pattern. Do not add `/internal/`. |
| 10 | MS1's example answers | Add the client that calls `GET /internal/plots/{id}/access` and forwards the token. | Owner: soil is returned. Second user: 403. MS1 stopped: 503. | Check that the `Authorization` header is forwarded. |
| 11 | The provider's documentation | Add the HTTPS call to Open-Meteo. Save the answer with `provider` and `fetchedAt`. Add a saved demo file. | A row per day in `weather_snapshot`. With the network off: stale copy or 503. | Print the provider's address you call and open it in a browser. |
| 12 | Your endpoints | Open Swagger UI. | The page lists your endpoints. Take a screenshot. | Check that the Swagger library matches your Spring Boot line. |
| 13 | Chapter 14 | Write unit tests for the rules. | The tests are green on your laptop. | Fix the code, not the expected value. |
| 14 | A working service | Write the Dockerfile. Add the service to Docker Compose. | The container starts and answers `/hello`. | Read the container log. |
| 15 | All of the above | Commit small steps with clear messages. Write the README. | Your name is on the commits. A teammate can start your service from the README. | Commit more often. |

Illustrative code for step 7 (ILLUSTRATIVE / NOT EXECUTED; names may differ in your workshop version):

```java
// In a controller method. The owner comes from the checked token, never from the body.
public PlotResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PlotRequest body) {
    String ownerSub = jwt.getSubject();
    return service.create(ownerSub, body);
}
```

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

## 15. Failure and security scenarios

| What breaks | What the user sees | What MS2 does | No data leak because |
|---|---|---|---|
| Open-Meteo is down | "Weather from 18:02 yesterday (not fresh)" or "Weather unavailable" | Stale copy under 24 hours, else 503 | Only public grid data is involved |
| MS1 is down | "Cannot check the owner now" (503) | Returns no private plot soil context | No check, no soil |
| Wrong owner | 403 | Refuses | The answer has no soil fields |
| Soil dataset is unavailable or the location is uncovered | "Soil information unavailable" | Returns null/UNKNOWN with the missing-source or coverage reason; never falls back to farmer entry | Plot context still requires ownership |
| Bad input | 400 with the bad field named | Saves nothing | — |
| Too many provider calls | Slower page | Uses saved snapshots first | — |

The provider's free use has a daily limit for non-commercial use (seen on 14 November 2026 in a search excerpt of its terms). Saving snapshots keeps the number of calls low. Show the credit "Weather data by Open-Meteo.com" on the page.

## 16. Your work, and what you hand to teammates

**You give to teammates**

| Artifact | For whom |
|---|---|
| JSON of `GET /internal/weather/daily` (fresh, stale, one `null` day, 503) | Students 4 and 6 |
| JSON of `GET /api/v1/environment/plots/{plotId}` (with soil, without soil, 403) | Student 3 |
| JSON of `GET /api/v1/climate/historical` | Student 4 |
| One saved demo weather file for the joint demo | The team |
| Your OpenAPI file | Everyone |

**Tell the others BEFORE you change:** a field name, a unit, the 24-hour limit, the low/typical/high rule, or what `null` means.

## 17. Safe extensions

**A. Easy, inside MS2 only**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Retain soil dataset versions | Low | Traceable provenance | Versions may disagree | MS2 | Identify the source/version used for each result |
| A "refresh now" button | Low | Fresh data in a demo | More provider calls | MS2 | Limit to one refresh per hour |
| Show the age of each value ("fetched 3 hours ago") | Low | Honest display | None | MS2 | New field only |

**B. Needs a contract discussion**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Add wind and humidity to the daily answer | Low | Better context | Larger JSON | MS4, MS6 | New optional fields |
| Change the stale limit | Low | Fits the team's demo | MS4 plans change behaviour | MS4 | Make it a setting; tell Student 4 |
| Percentiles instead of "second smallest, second largest" | Medium | More standard | Numbers change | MS4, MS5 | New method name in the answer |

**C. Needs team and professor approval**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Select or change a soil dataset | To assess | Sourced soil context | Coverage, licensing, resolution and category mapping | MS3 | Agree the mapping and retain provenance; unavailable values remain UNKNOWN |
| A second weather provider as backup | Medium | Fewer outages | Two sources may disagree | MS4 | Save the provider name with each value |
| The provider's seasonal forecast | High | Looks like "prediction" | Coarse and easy to over-trust | MS4, MS5 | Label it clearly; keep past-year scenarios |

## 18. Five-minute defense

**Script (about five minutes, simple English)**

The script below describes the planned service. Only Hello/health and Eureka are implemented for the current evaluation.

"My service is MS2, Agro-Environment. The problem: crops lose water with the weather, and the soil matters for the crop. My service keeps weather, past climate and dataset-sourced soil information, each with source and date.

The planned service would use its own database, `environment_db`. Proposed weather and climate tables would hold public grid data; plot-associated soil context would be private. No business database or tables are currently implemented.

A request comes like this. The browser sends it with a token to the Gateway, then to me. For plot context, the planned service first asks MS1 about ownership and location. Weather would come from a sourced snapshot or Open-Meteo. Soil would be retrieved from the selected dataset for those coordinates, with its own provenance.

One REST call: I call `GET /internal/plots/{id}/access` on MS1 with the user's token.

One failure: Open-Meteo is down. If my copy is younger than 24 hours, I give it and mark it stale. If not, I answer 503. I never invent a number.

My tests: wrong owner, missing pH, stale copy, old copy, a missing day, the low-typical-high rule.

Why not another design? If MS3 and MS4 called the provider alone, they would have different numbers. One service, one timestamp."

**Ten questions you may get**

1. What is ET0?
2. Is your weather measured on the farm?
3. What is the difference between forecast and historical climate?
4. Why is soil private and weather not?
5. What do you answer when there is no pH?
6. Why 24 hours?
7. How do you compute low, typical and high?
8. Can you predict next July?
9. Why not use the soil map service?
10. Why do you call MS1?

**Model answers**

1. Reference evapotranspiration: the water a well-watered grass field loses in a day, in mm. The provider computes it.
2. No. It is a model value for a grid cell of several kilometres. We never write "measured".
3. A forecast is for the next days. Historical climate is past years. We use past years as scenarios.
4. Dataset source values may be shared, but the API associates them with a private plot, so MS1 must verify access. Coordinate-only weather data is public grid context.
5. `null` with the label UNKNOWN. Never a default value.
6. It is a team assumption and a setting. The professor may ask another value.
7. Ten monthly totals, sorted: second smallest, middle, second largest.
8. No. I can say what past Julys were. That is a scenario.
9. No soil dataset has been selected yet. Coverage, licensing, version and spatial resolution must be checked. Dataset context is the intended source; manual entry is superseded.
10. To know the owner and the place of the plot. MS1 is the only register.

## 19. Definition of Done

This is a future business-implementation checklist, not the scope of the current Hello evaluation. Each future item will require its own evidence.

- [ ] The service starts with one command and answers `GET /hello`.
- [ ] It uses only its own database `environment_db`.
- [ ] Every endpoint of chapter 7 exists and is in Swagger UI (screenshot).
- [ ] Good input gives 200 or 201. Bad input gives 400 or 422. No token gives 401. Another user gives 403.
- [ ] The tests of chapter 14 run. You keep the real output.
- [ ] The service is in Eureka, reads Config Server, and works through the Gateway.
- [ ] The service runs in Docker Compose with the others.
- [ ] Your commits are regular and carry your name.
- [ ] The README says how to run and test the service.
- [ ] You did not read or write another service's database.
- [ ] You can say the sentence at the end of this chapter without notes.
- [ ] With the network off, you can show the stale answer and the 503 answer.
- [ ] Students 3, 4 and 6 have your example JSON files.

**Say it without notes:** "My service solves the question 'what are the weather, the past climate and the soil of this plot?'. It is planned to receive verified plot coordinates from MS1 and soil information from a selected dataset, never from farmer submission. It stores weather snapshots, monthly climate summaries and soil observations, each with source and date. It sends soil and climate to MS3 and ET0 to MS4 and MS6. It uses Spring Boot and calls Open-Meteo over HTTPS because that provider gives ET0 without a key for non-commercial use. If Open-Meteo fails, it gives a recent saved copy marked stale, or a clear 503, never an invented number."

## 20. Sources, assumptions, open decisions, handoff

**Sources**

| Source | Status |
|---|---|
| Official mini-project presentation (13 slides) | VERIFIED, read on 16 November 2026 |
| Official module sheet | VERIFIED, read on 16 November 2026 |
| Team proposal "AquaWise Technical Architecture Proposal v1" | Read in full. PROPOSED, not approved. |
| Professor's messages to the team; team repository | NOT SEEN by the author |
| Vendor pages listed in file 00, section 13 | VERIFIED on the dates given there |

**Extra sources for MS2**

| Source | Status |
|---|---|
| Open-Meteo forecast documentation, https://open-meteo.com/en/docs | VERIFIED on 14 November 2026: daily ET0 and rain, up to 16 days |
| Open-Meteo historical documentation, https://open-meteo.com/en/docs/historical-weather-api | VERIFIED: endpoint `/v1/archive`, data from 1940, grid about 25 km (ERA5) or 11 km (ERA5-Land), 5-day delay, `timezone` parameter |
| SoilGrids, https://isric.org/explore/soilgrids | Historical source reference only, not a selected project dataset. Availability, license, coverage and resolution must be verified before adoption. |

**Assumptions (ASSUMED)**

- Stale limit 24 hours. Ten past years. The simple low/typical/high rule. Places rounded to 2 decimals.
- Past days for MS6 come from the provider's model, label ESTIMATED.

**Open decisions**

- Team: accept `GET /internal/weather/daily` (file 00, section 7)?
- Team: is temperature needed in the daily answer for the MVP?
- Professor: are soil and weather accepted in one service? Is "prediction" accepted as scenarios from past years?

**Handoff to the next student.** Student 3 (MS3) needs your environment answer with and without soil. Student 4 (MS4) needs your daily weather answer. Give both their example files before they write a client.

**This handbook is a proposed plan. It is not deployed code. No output in it was produced by running a program.**

## Self-test

Try to answer before you look at the answer key below.

1. Which label does a value for next Tuesday get?
2. The dataset has no valid pH for the location. What is in the answer?
3. The provider is down and your copy is 30 hours old. What do you answer?
4. Who tells MS2 where the plot is?
5. What is "typical" for a month?
6. May MS2 multiply ET0 by a crop number?

## Answer key

1. FORECAST.
2. `"ph": null` and `"phKind": "UNKNOWN"`.
3. 503 with code `WEATHER_UNAVAILABLE`. No number.
4. MS1, in the access answer.
5. The middle of the ten monthly totals of past years.
6. No. That is ETc, and only MS4 computes it.


## Environmental alerts and notifications design extension

This is the latest agreed MS2 design, reported as approved by the professor by the team. It is documentation only. The main submission implements GET /hello and health plus Eureka, with no alert controllers, repositories, migrations, database, security platform or notification UI. MS3 still owns crop suitability; MS4 still owns ETc and water-demand calculations.

### Planned REST API

All private business paths require a validated farmer JWT and ownership verification through MS1. UUID identifiers are required. ownerSub comes from the validated JWT, never from a request field.

| Method | Path | Proposed success | Main errors |
| --- | --- | --- | --- |
| POST | /api/v1/environment/alert-rules | 201 and created rule | 400 invalid fields/threshold, 401, 403, 404 plot, 503 ownership unavailable |
| GET | /api/v1/environment/alert-rules | 200, own rules | 401 |
| PUT | /api/v1/environment/alert-rules/{id} | 200, updated own rule | 400, 401, 403/404, 409 conflict, 503 |
| DELETE | /api/v1/environment/alert-rules/{id} | 204, disable/soft-delete own rule | 401, 403/404, 503 |
| GET | /api/v1/environment/plots/{plotId}/alerts | 200, own plot notifications | 401, 403/404, 503 |
| PATCH | /api/v1/environment/alerts/{id}/read | 200, mark own alert read idempotently | 401, 403/404, 503 |

POST body example (design only; the UUID is not a seeded plot):

```json
{"plotId":"c41d0000-0000-4000-8000-000000000007","type":"HIGH_TEMPERATURE","threshold":40,"enabled":true}
```

Proposed validation: HIGH_TEMPERATURE uses Celsius (-20 to 60); HEAVY_RAINFALL uses daily forecast millimeters (greater than 0, at most 500); PROLONGED_DRY_WEATHER uses an integer 2-7 days. A dry period means all N consecutive forecast days have rainfall below a configurable cutoff, initially 1 mm/day. These are threshold notices, not scientific risk scores or irrigation instructions. Values and limits need implementation-time validation and configuration.

### Proposed tables and class attributes

AlertRule maps to alert_rule: id UUID primary key, ownerSub String, plotId UUID external reference, type AlertType, threshold Decimal, enabled Boolean, deleted Boolean, createdAt Instant, updatedAt Instant and version Long. The type determines whether the threshold unit is C, mm/day or days.

EnvironmentalAlert maps to environmental_alert: id UUID primary key, ruleId UUID local reference, ownerSub String, plotId UUID external reference, type AlertType, forecastStart/forecastEnd LocalDate, threshold Decimal snapshot, forecastValue Decimal, unit String, severity AlertSeverity, status AlertStatus, source String, dataKind FORECAST, sourceFetchedAt Instant, evaluatedAt Instant and nullable readAt Instant.

One AlertRule has zero or more EnvironmentalAlert records. Every EnvironmentalAlert belongs to exactly one local rule. Soft-deleting a rule stops evaluation while preserving notification history. A unique key on (ruleId, forecastStart, forecastEnd) prevents duplicate alerts for the same forecast period. ownerSub and plotId are external identifiers, with no foreign keys into another microservice database. No schema or entity is implemented in this submission.

### Planned communications and workflow

1. The farmer opens the future Angular environment page and selects a plot, rule type and threshold.
2. Angular sends the POST through the planned Gateway. MS2 validates the JWT and calls MS1 GET /internal/plots/{plotId}/access through OpenFeign for ownership and coordinates. Failed ownership or an unavailable MS1 blocks the operation.
3. In the planned workflow, MS2 would save the rule in its proposed environment_db. A planned scheduled evaluator obtains an appropriately authorized service identity and rechecks ownership. Service-account permissions must be agreed with MS1/Keycloak; stored farmer access tokens must not be used as a shortcut.
4. MS2 requests a dated Open-Meteo forecast with explicit units and Africa/Tunis calendar dates. It evaluates only active rules, preserving source and fetch timestamps. Forecast values remain FORECAST, never actual measurements. Missing rainfall, dates or coordinates produce no invented values or safe-condition claim.
5. A satisfied rule creates one warning per rule/forecast period, initially UNREAD, with source, dates and severity. Future severity policy must remain a documented warning classification, not a crop-damage or soil-moisture estimate.
6. The planned Angular notification bell reads private alerts, shows unread count, severity and affected plot, and PATCH marks an alert READ with readAt. This interface is not implemented in the Hello submission.

No real soil dataset, MS1 ownership endpoint, Keycloak realm or database configuration is claimed to work. Current MS2 has only the Hello initialization. Open-Meteo integration, persistence, scheduled evaluation and notifications await the later implementation phase. See the existing MS2 class diagram for the planned model; other service responsibilities and contracts remain unchanged.
