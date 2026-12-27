# MS4 — Water Demand Estimates — Student Handbook

## 1. Cover

| | |
|---|---|
| Service | MS4 "Water Demand Estimates" |
| Owner | Student 4 (name: to assign) |
| Technology | Java and Spring Boot (use the versions of the course workshops) |
| Own database | `water_estimate_db` (PROPOSED: MySQL. The official deck lists H2 and MySQL.) |
| Status | **PROPOSAL. NOT YET APPROVED by the professor. NOT implemented.** |
| Source | Team proposal v1; official mini-project presentation and module sheet |
| Last check of sources | 16 November 2026 |
| Read together with | `00_AquaWise_Shared_Integration_Rules.md` |

> **Today I can do:** Take a calculator. Compute 1.15 × 6.0, then × 5000 ÷ 1000, then ÷ 0.90. You should get 6.9, then 34.5, then 38.33. You just did the whole formula of this service by hand.

> **No one should modify this contract without notifying:** Students 5 and 6 (they consume your event), Students 1, 2 and 3 (you call them), and Student 5 again (MS5 calls your seasonal endpoint).

Status words (VERIFIED, PROPOSED, ASSUMED, TEACHING EXAMPLE and others) are explained at the top of file 00.

## 2. Simple explanation

**The farmer's problem.** Ahmed planted tomato on Plot A. Each day he asks himself: "About how much water does this crop use now?" He has no tool to estimate it.

**What we build.** MS4 is the calculator of AquaWise. It takes three numbers from three services and applies one formula:

- the **area** of the plot (from MS1),
- **ET0**, the water a reference grass field loses in a day (from MS2),
- **Kc**, how this crop compares with that grass today (from MS3).

**Why this service exists.** A water number must come from **one** place. If MS5 or MS6 also computed it, two screens would show two different numbers.

**What the farmer sees.** A table for the week: one line per day with ET0, Kc, the crop's water use, and the volume to apply if he declared an efficiency. Under it: the sources, the time of the weather data, and three limits in plain words.

**Very important.** The result is a **reference estimate**. It is not an order to pump. Chapter 10 explains why.

## 3. Story of Ahmed

All values here are a TEACHING EXAMPLE.

1. **Input.** Ahmed asks an estimate for his tomato planting, from 5 to 11 July 2027.
2. **Action.** MS4 asks MS3 for the Kc of these 7 days. MS3 answers 1.15 each day (middle stage), and says: Plot A, Ferme Ahmed.
3. **Action.** MS4 asks MS1 for Plot A. MS1 answers: 5,000 m², efficiency 0.90 (DECLARED), place 35.68, 10.10.
4. **Action.** MS4 asks MS2 for the daily weather at that place. MS2 answers: ET0 6.0 mm each day, rain 0.0 mm, fetched yesterday at 18:02, not stale.
5. **Result per day.** ETc = 1.15 × 6.0 = 6.9 mm. Crop use = 6.9 × 5,000 ÷ 1,000 = 34.5 m³. Gross = 34.5 ÷ 0.90 = 38.33 m³.
6. **Result for the week.** ETc 48.3 mm. Crop use 241.5 m³. Gross 268.3 m³.
7. **Action.** MS4 saves the estimate as plan 1, revision 1, with all inputs. Then it publishes the event `water.plan.created` with the 7 daily values.
8. **Later.** MS5 and MS6 each receive the event and save their own copy.

Tiny prediction question: for Plot B, Ahmed gave no efficiency. What does MS4 answer for the gross volume? (Answer in chapter 10.)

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

- The formula `ETc = Kc × ET0` and the change from millimetres to cubic metres.
- A day-by-day and week estimate for one planting. Saved as a "plan".
- A seasonal estimate for one scenario (low, typical or high), when MS5 asks.
- The plan event with daily values.

**Out of scope**

- Water sources, deliveries, basins, "is it enough?" (MS5).
- What the farmer really applied (MS6).
- Crop tables (MS3). Weather storage (MS2). Plots (MS1).
- A schedule of irrigation days. A pump order. A soil water balance.

**What NOT to do. Each line would damage a teammate's work.**

| Do not | Why it hurts |
|---|---|
| Compare the estimate with a basin volume | That is the budget. It belongs to MS5 (Student 5). |
| Keep your own table of Kc | MS3 (Student 3) owns Kc. Two tables will disagree. |
| Call Open-Meteo yourself | MS2 (Student 2) owns weather. You would have another timestamp. |
| Send only the weekly total in the event | MS5 and MS6 need each day. They would have to divide, and that is a second calculation. |
| Subtract forecast rain from ETc | Not all rain reaches the roots. Show rain; do not subtract it. |
| Use efficiency 1 when it is unknown | The gross volume would look real. It must be `null`. |
| Rename `grossM3` or change its unit | Two consumers read it. |

## 6. Data model and ownership

MS4 owns three tables. Types are PROPOSED.

**Table `week_estimate`** (this is "the plan")

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | The `planId` |
| `revision` | number | yes | 1 at first. +1 each time the same plan is computed again |
| `plantingId`, `plotId`, `farmId` | UUID | yes | IDs only, from MS3's answer |
| `ownerSub` | text | yes | From the token |
| `startDate`, `endDate` | local date | yes | 1 to 7 days |
| `areaM2` | decimal | yes | Copy of the input used |
| `efficiencyFraction` | decimal | no | Copy of the input used. `null` if not declared |
| `cropProfileVersion` | number | yes | From MS3 |
| `weatherProvider`, `weatherFetchedAt`, `weatherStale` | text, UTC time, true/false | yes | From MS2 |
| `methodVersion` | text | yes | `fao56-single-kc-v1` |
| `published` | true/false | yes | False until the event is sent |
| `createdAt` | UTC time | yes | When |

**Table `daily_estimate`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `planId`, `revision`, `date` | UUID, number, local date | yes | One row per day of a plan revision |
| `et0Mm`, `kc`, `rainMm` | decimal | yes | Inputs of the day |
| `etcMm` | decimal | yes | `kc × et0Mm`. Label ESTIMATED |
| `cropUseM3` | decimal | yes | `etcMm × areaM2 ÷ 1000`. Label ESTIMATED |
| `grossM3` | decimal | no | `cropUseM3 ÷ efficiencyFraction`. `null` if efficiency is unknown |

**Table `seasonal_estimate`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID |
| `plantingId`, `plotId`, `farmId`, `ownerSub` | — | yes | As above |
| `scenario` | LOW, TYPICAL, HIGH | yes | Which past-years value of ET0 was used |
| `month`, `et0Mm`, `meanKc`, `etcMm`, `cropUseM3`, `grossM3` | — | yes (gross: no) | One row per month. Label SCENARIO |
| `methodVersion`, `createdAt` | — | yes | As above |

**Why save the inputs?** So that anyone can compute the plan again by hand and get the same result. This is your best defense.

**Unknown data.** `grossM3 = null` when efficiency is unknown. Never use 1. Never use 0.

## 7. API contract

All endpoints are PROPOSED. They do not exist in a repository yet. All need a JWT.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `POST /api/v1/water-estimates/week` | Compute, save and publish a plan for 1 to 7 days | Front end | 201 | 400, 401, 403, 404, 422, 503 |
| `GET /api/v1/water-estimates/week/{planId}` | Read a saved plan with its inputs | Front end | 200 | 401, 403, 404 |
| `POST /internal/water-estimates/season` | Compute one seasonal scenario for a planting | MS5 | 200 | 400, 401, 403, 404, 422, 503 |

Notes: "a saved week estimate is a plan" and the `GET` are small clarifications of v1 (file 00, section 7). The seasonal answer contains `farmId` and `plotId`, because MS5 needs them.

**Exchange 1: week estimate** (ILLUSTRATIVE / NOT EXECUTED)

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
      "rainMm": 0.0, "cropUseM3": 34.5, "grossM3": 38.33 }
  ],
  "totals": { "etcMm": 48.3, "cropUseM3": 241.5, "grossM3": 268.33, "forecastRainMm": 0.0 },
  "resultKind": "ESTIMATED",
  "limits": [
    "Reference crop water use, not a pumping order.",
    "Forecast rain is shown, not subtracted.",
    "No soil water balance: it does not say when to irrigate." ] }
```

(The real answer has seven day lines. Numbers are rounded here for reading.)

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

## 8. Request flow

```mermaid
sequenceDiagram
    participant B as Browser
    participant G as Gateway
    participant M4 as MS4
    participant M3 as MS3
    participant M1 as MS1
    participant M2 as MS2
    participant D as water_estimate_db
    participant Q as RabbitMQ
    B->>G: POST /api/v1/water-estimates/week + token
    G->>M4: same request + token
    M4->>M3: GET /internal/plantings/{id}/kc + token
    M3-->>M4: Kc per day, plotId, farmId
    M4->>M1: GET /api/v1/plots/{plotId} + token
    M1-->>M4: areaM2, efficiency, place
    M4->>M2: GET /internal/weather/daily + token
    M2-->>M4: ET0 and rain per day, source, time
    M4->>M4: apply the formula
    M4->>D: save plan and days (one transaction)
    M4-->>B: 201 plan
    M4->>Q: water.plan.created (daily values)
```

Every arrow:

| Sender → receiver | What is sent | Why MS4 waits | If it fails |
|---|---|---|---|
| MS4 → MS3 | Planting ID, dates, token | No Kc, no formula. MS3 also checks the owner of the planting | 503 `CROP_SERVICE_UNAVAILABLE`; nothing saved |
| MS4 → MS1 | Plot ID, token | No area, no volume. MS1 checks the owner again | 503 `FARM_SERVICE_UNAVAILABLE`; nothing saved |
| MS4 → MS2 | Place, dates, token | No ET0, no formula | 503 `WEATHER_UNAVAILABLE`; nothing saved |
| MS4 → RabbitMQ | The plan event | It does **not** wait for MS5 or MS6 | The plan stays saved with `published = false`. Send it again later |

**Who authorizes?** MS4 reads `sub` from the token. MS3 refuses if the planting is not the user's. MS1 refuses if the plot is not the user's. For reading a saved plan, MS4 compares `sub` with the plan's `ownerSub`.

**Order matters.** MS3 first, because only MS3 knows which plot the planting is on.

**Timeouts (ASSUMED).** 3 seconds to connect, 5 seconds to read, for each of the three calls.

## 9. Events (asynchronous messages)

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

## 11. Proposed project layout

All paths are PROPOSED. They are not paths of an existing repository.

```
ms4-water-demand/
  pom.xml                      # list of libraries (use the workshop versions)
  Dockerfile                   # how to build the box for this service
  src/main/java/tn/esprit/aquawise/waterdemand/
    controller/                # receives HTTP requests, returns status codes
    dto/                       # JSON shapes that go in and out, with validation
    service/                   # the business rules; no HTTP here
    repository/                # reads and writes ONLY water_estimate_db
    entity/                    # Java classes saved as table rows
    client/                    # small interfaces to call other services
    messaging/                 # event publisher or consumer (only if chapter 9 says so)
    config/                    # security, clients, settings
  src/main/resources/
    application.yml            # name of the service, link to Config Server
  src/test/java/tn/esprit/aquawise/waterdemand/   # tests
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

For MS4, add the hand calculation of chapter 10 to your design papers. It is the fastest way to show the professor that the service has real logic.

## 13. Implementation steps AFTER approval

Start this chapter only after the design is approved. Each step is small. Write down the **real** output you see. Never copy an "expected" output into a report as if it happened.

| # | You start with | Small action | Evidence you should see | If it fails |
|---|---|---|---|---|
| 1 | A laptop | Install the tools of the workshops: Java, Git, Docker, an editor. | `java -version` prints a version. | Use the version of the workshops. Ask the team. |
| 2 | The workshop versions of Spring Boot and Spring Cloud | Create an empty Spring Boot project named `ms4-water-demand`. Add: web, validation, JPA, database driver, Eureka client, Config client, security resource server, Swagger. | The project starts and prints "Started". | Read the first error line. Most often two versions do not match. |
| 3 | The empty project | Add `GET /hello` that returns a short text. | The browser shows the text. | Check the port and the controller annotation. |
| 4 | A running database | Connect to your own database `water_estimate_db`. | The service starts without a database error. | Check the address, the user and the password. |
| 5 | Chapter 6 | Write the first entity and its repository. | A test saves one row and reads it back. | Compare field names with chapter 6. |
| 6 | Chapter 7 | Write the first endpoint with a DTO and validation. | 201 for good JSON, 400 for bad JSON. | Check the validation annotations on the DTO. |
| 7 | A JWT from Keycloak | Protect the endpoints. Read `ownerSub` from the token. | No token gives 401. Another user gives 403. | Check the issuer address (file 00, section 5.4, and the JWT guide). |
| 8 | Eureka and Config Server running | Register the service. Read settings from Config Server. | The service appears on the Eureka page. | Check the service name and the Config Server address. |
| 9 | The Gateway | Add your routes from file 00, section 6. | The same request works through the Gateway. | Check the path pattern. Do not add `/internal/`. |
| 10 | Example answers of MS3, MS1 and MS2 | Write the formula as plain functions with no HTTP inside. Then add the three clients, in this order: MS3, MS1, MS2. Forward the token. | The hand example gives 6.9, 34.5 and 38.33. With one service stopped: 503 and no row saved. | Test the functions alone first. Then one client at a time, against a saved example answer. |
| 11 | A running RabbitMQ | After the save, publish the event with all days. Set `published = true`. | The message is visible in the RabbitMQ management page with 7 day lines. | Check the exchange name and the routing key of file 00. |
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

## 15. Failure and security scenarios

| What breaks | What the user sees | What MS4 does | No data leak because |
|---|---|---|---|
| MS1, MS2 or MS3 is down | "Cannot compute now: the ... service does not answer" (503) | Saves nothing, publishes nothing | No partial plan exists |
| ET0 missing for a day | 422 with the day named | Saves nothing | — |
| Weather is stale | The plan, with "weather from 18:02 yesterday" | Saves with `weatherStale = true` | — |
| RabbitMQ is down | The plan is shown | Keeps `published = false`; sends later | — |
| Wrong owner | 403 | Refuses | MS3 and MS1 refuse before any number is computed |
| Old plans while a service is down | Old plans are still readable | Reads only its own database | Owner is compared with the plan's `ownerSub` |

## 16. Your work, and what you hand to teammates

**You give to teammates**

| Artifact | For whom |
|---|---|
| The event JSON with 7 days (file 00, section 4.1) and one example with `grossM3: null` | Students 5 and 6 |
| JSON of the seasonal answer (LOW, TYPICAL, HIGH, and one 503) | Student 5 |
| JSON of the week answer | Front-end owner |
| The hand-checked numbers of chapter 10 | Everyone, for the joint test |
| Your OpenAPI file | Everyone |

**Tell the others BEFORE you change:** any event field, the meaning of `revision`, the unit of a volume, the formula, or `methodVersion`.

## 17. Safe extensions

**A. Easy, inside MS4 only**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Show the formula steps in the answer ("6.9 = 1.15 × 6.0") | Low | Easy to explain | None | MS4 | New text field only |
| List all plans of a planting | Low | History | None | MS4 | New endpoint |
| Convert m³ to litres for display | Low | Familiar unit | Mixing units | Front end | Keep `M3` fields; add a display field |

**B. Needs a contract discussion**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| A second scenario line "with forecast rain counted in full" | Low | Shows the effect of rain | Farmers may under-irrigate | MS5, MS6 | Clearly labelled "illustration"; never sent in the event |
| Plans longer than 7 days | Medium | Fewer clicks | Forecast is weaker far ahead | MS2, MS5, MS6 | Keep the event shape; more day lines |
| Seasonal estimate for a crop not yet planted | Medium | Compare crops by water | Needs a new Kc endpoint in MS3 | MS3, MS5 | New endpoint; old ones unchanged |

**C. Needs team and professor approval**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Soil water balance ("when to irrigate") | High | Real scheduling | Needs soil depth and water-holding data nobody has | MS2, MS3 | New `methodVersion`; keep v1 |
| Climate correction of Kc | Medium | Better for dry, windy places | More inputs; harder to hand-check | MS2 | New `methodVersion` |
| A transactional outbox for events | Medium | No lost events | More code to explain | MS5, MS6 | Event shape unchanged |

## 18. Five-minute defense

**Script (about five minutes, simple English)**

"My service is MS4, Water Demand Estimates. The problem: the farmer wants to know about how much water his crop uses. My service is the only calculator for that.

It has its own database, `water_estimate_db`. I save each plan with all its inputs, so anyone can compute it again by hand.

A request comes like this. The browser sends it with a token through the Gateway. I ask MS3 for Kc, MS1 for the area and efficiency, and MS2 for ET0. Then I compute: ETc equals Kc times ET0. Millimetres times square metres, divided by one thousand, gives cubic metres. Divided by efficiency gives the gross volume.

One REST call: `GET /internal/plantings/{id}/kc` on MS3. I must wait for it, because without Kc I cannot compute.

One event: after I save a plan, I publish `water.plan.created` with one value per day. MS5 and MS6 each keep a copy.

One failure: if MS2 is down, I answer 503 and save nothing. I never invent ET0.

My tests: the hand example gives 6.9 millimetres, 34.5 and 38.33 cubic metres. Unknown efficiency gives a null gross volume.

Why not another design? If MS5 computed water too, two screens could disagree. One formula, one owner."

**Ten questions you may get**

1. What are ET0, Kc and ETc?
2. How do you go from millimetres to cubic metres?
3. Does your result tell the farmer how much to pump today?
4. Why do you not subtract the rain?
5. What if the efficiency is unknown?
6. Why do you call three services and not keep the data yourself?
7. Why does the event have daily values?
8. What happens if RabbitMQ is down?
9. Can an event arrive twice?
10. Is the seasonal number a forecast?

**Model answers**

1. ET0: water lost by a reference grass field. Kc: the crop compared with that grass. ETc = Kc × ET0: the crop's water use.
2. One mm on one m² is one litre. So mm × m² ÷ 1,000 = m³.
3. No. It is a reference estimate. It has no soil water balance.
4. Not all rain reaches the roots. The rule for "effective rain" is for months, not days. We show rain and do not subtract it.
5. I give the crop use and leave the gross volume `null`. I never assume 1.
6. Each fact has one owner. If I kept copies, they would go out of date.
7. MS5 needs a date for its projection and MS6 compares day by day. A total would force them to compute again.
8. The plan is saved and shown. It keeps `published = false` and is sent later.
9. Yes. So each event has an ID and consumers ignore duplicates. We do not claim exactly-once.
10. No. It is a scenario from past years, labelled SCENARIO.

## 19. Definition of Done

You are done when you can show each line, with real evidence from your own laptop.

- [ ] The service starts with one command and answers `GET /hello`.
- [ ] It uses only its own database `water_estimate_db`.
- [ ] Every endpoint of chapter 7 exists and is in Swagger UI (screenshot).
- [ ] Good input gives 200 or 201. Bad input gives 400 or 422. No token gives 401. Another user gives 403.
- [ ] The tests of chapter 14 run. You keep the real output.
- [ ] The service is in Eureka, reads Config Server, and works through the Gateway.
- [ ] The service runs in Docker Compose with the others.
- [ ] Your commits are regular and carry your name.
- [ ] The README says how to run and test the service.
- [ ] You did not read or write another service's database.
- [ ] You can say the sentence at the end of this chapter without notes.
- [ ] The hand example of chapter 10 passes as an automatic test.
- [ ] The event you publish has one line per day, and you can show it in the RabbitMQ page.
- [ ] With one upstream service stopped, no plan row is saved (show the empty table).

**Say it without notes:** "My service solves the question 'about how much water does this crop use on this plot, per day and per week?'. It receives the area from MS1, ET0 from MS2 and Kc from MS3. It stores each estimate with its inputs, sources and method version. It sends the answer to the farmer and a plan event with daily values to MS5 and MS6. It uses Spring Boot, OpenFeign for the three calls and RabbitMQ for the event. If one of the three services fails, it answers 503 and saves no plan."

## 20. Sources, assumptions, open decisions, handoff

**Sources**

| Source | Status |
|---|---|
| Official mini-project presentation (13 slides) | VERIFIED, read on 16 November 2026 |
| Official module sheet | VERIFIED, read on 16 November 2026 |
| Team proposal "AquaWise Technical Architecture Proposal v1" | Read in full. PROPOSED, not approved. |
| Professor's messages to the team; team repository | NOT SEEN by the author |
| Vendor pages listed in file 00, section 13 | VERIFIED on the dates given there |

**Extra sources for MS4**

| Source | Status |
|---|---|
| FAO-56 chapter 6, https://www.fao.org/4/x0490e/x0490e0b.htm | VERIFIED on 14 November 2026: Kc tables and the stage formula. The Kc values assume a sub-humid climate with moderate wind |
| FAO AQUASTAT note on ETc, https://www.fao.org/aquastat/en/data-analysis/irrig-water-use/irrig-water-requirement/ | VERIFIED on 14 November 2026: `ETc = Kc × ET0`; its figure is a net figure |
| FAO monthly rule for effective rain, https://www.fao.org/4/s2022e/s2022e08.htm | VERIFIED on 14 November 2026: the rain formulas there are monthly, so they are not used for a 7-day plan |
| RabbitMQ reliability, https://www.rabbitmq.com/docs/reliability | VERIFIED: with acknowledgements delivery is at-least-once; consumers must handle duplicates |

**Assumptions (ASSUMED)**

- A plan covers 1 to 7 days. The same planting and start date give a new revision of the same plan.
- Stale weather under 24 hours is accepted and flagged.
- The seasonal estimate uses the mean Kc of each month.

**Open decisions**

- Team: accept `cropUseM3` and `plantingId` in the event (file 00, section 7)?
- Team: is the `published` flag with a re-send job enough for the first milestone?
- Professor: are scenarios from past years accepted as "prediction"?

**Handoff to the next student.** Students 5 and 6 cannot start their consumers without your event example. Give them the JSON file and the 7 hand-checked daily values first.

**This handbook is a proposed plan. It is not deployed code. No output in it was produced by running a program.**

## Self-test

Try to answer before you look at the answer key below.

1. Write the formula for ETc.
2. ETc is 6.9 mm on 5,000 m². How many cubic metres?
3. Efficiency is unknown. What is `grossM3`?
4. Why must the event contain each day?
5. MS2 does not answer. What does MS4 do?
6. May MS4 say "you have enough water"?

## Answer key

1. `etcMm = kc × et0Mm`.
2. 6.9 × 5,000 ÷ 1,000 = 34.5 m³.
3. `null`, with the label UNKNOWN.
4. MS5 and MS6 work day by day. A total would force them to compute again.
5. It answers 503, saves no plan and publishes no event.
6. No. That is the budget. It belongs to MS5.
