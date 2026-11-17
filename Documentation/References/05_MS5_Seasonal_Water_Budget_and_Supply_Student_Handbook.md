# MS5 — Seasonal Water Budget and Supply — Student Handbook

## 1. Cover

| | |
|---|---|
| Service | MS5 "Seasonal Water Budget & Supply" |
| Owner | Student 5 (name: to assign) |
| Technology | Java and Spring Boot (use the versions of the course workshops) |
| Own database | `supply_db` (PROPOSED: MySQL. The official deck lists H2 and MySQL.) |
| Status | **PROPOSAL. NOT YET APPROVED by the professor. NOT implemented.** |
| Source | Team proposal v1; official mini-project presentation and module sheet |
| Last check of sources | 16 November 2026 |
| Read together with | `00_AquaWise_Shared_Integration_Rules.md` |

> **Today I can do:** Take a sheet of paper. Draw two farmers: one with a basin, one who irrigates directly when the canal water comes. Under each, write what AquaWise may say and what it may NOT say (chapter 10).

> **No one should modify this contract without notifying:** Students 4 and 6 (you consume their events), Student 4 again (you call the seasonal endpoint), and Student 1 (you call the farm check).

Status words (VERIFIED, PROPOSED, ASSUMED, TEACHING EXAMPLE and others) are explained at the top of file 00.

## 2. Simple explanation

**The farmer's problem.** Knowing what the crop needs is half of the story. The other half: will the water be there? In many places, irrigation water comes in **turns**: a set day, for some hours. Turns can come late. Some farmers store water in a basin. Others irrigate directly while the water flows.

**What we build.** MS5 keeps the farmer's side of the water story:

1. his **water source** (with a basin or without),
2. the **deliveries** he expects and the ones he received,
3. **readings** of his basin, if he has one,
4. copies of the **planned** water (from MS4) and the **recorded** water (from MS6),
5. **season scenarios** (low, typical, high) that it asks from MS4.

**Two ideas you must never mix.**

| Idea | Question | Owner |
|---|---|---|
| Crop NEED | "How much water would the crop use?" | MS4 computes it. |
| Water ACCESS | "How much water can the farmer reach, and when?" | MS5 records it. |

MS5 puts need and access **side by side**. It does not compute need.

**What the farmer sees.** A supply page: "Delivery expected 8 July, received 10 July: 2 days late." For a basin owner: "If your entries are right, the basin covers the plan until 7 July." For a farmer without a basin: no balance at all.

## 3. Story of Ahmed

All values here are a TEACHING EXAMPLE.

**Ahmed has a basin.**

1. **Input.** Ahmed creates a source: "Basin near Plot A", with storage, capacity 200 m³.
2. **Input.** On 5 July in the morning he reads the basin: 150 m³. He also enters a delivery expected on 8 July: 100 m³.
3. **Event.** MS4's plan arrives: 38.33 m³ gross per day, 5 to 11 July. MS5 saves its copy.
4. **Result.** MS5 shows two lines:
   - With confirmed water only (150 m³): covered until 7 July; first day not covered: 8 July.
   - If the expected delivery comes (150 + 100): covered until 10 July; first day not covered: 11 July.
5. **Event.** Ahmed records 36 m³ on 5 July in MS6. The record event arrives. For 5 July, MS5 now counts 36, **not** 36 + 38.33.

**His neighbour Salma has no basin.** She irrigates during her turn.

1. **Input.** Source: "Canal turn", no storage.
2. **Input.** Delivery expected Thursday 8 July. She marks it received on Saturday 10 July, 6 hours, flow unknown.
3. **Result.** "2 days late. Volume: UNKNOWN." No balance. No "enough". No date when water "runs out".

Tiny prediction question: Salma later finds her flow: 12 litres per second. What volume can MS5 show for 6 hours? (Answer in chapter 10.)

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

- Water sources, deliveries (expected and received), basin readings.
- Copies of plan days and recorded use, built from events.
- Lateness of deliveries.
- A conditional stock projection, **only** when the source has storage.
- Season scenarios (low, typical, high), by asking MS4.

**Out of scope**

- `ETc`, Kc, ET0, or any crop formula (MS4).
- Recording irrigation (MS6). MS5 only keeps a copy.
- Weather (MS2). Crops (MS3). Plots (MS1).
- Pump control, sensors, automatic alerts by SMS.

**What NOT to do. Each line would damage a teammate's work.**

| Do not | Why it hurts |
|---|---|
| Compute `Kc × ET0` "just for the budget" | Two formulas would give two numbers. Ask MS4 (Student 4). |
| Divide a weekly total by 7 | The event already has each day. Dividing is a second calculation. |
| Show a balance or a "runs out" date without storage | There is no stored water. The number would be invented. |
| Write "enough", "not enough", "adequate" for a farm without storage | MS5 cannot know what the soil holds. It is a false verdict. |
| Count a planned day **and** a recorded day together | The same water is subtracted twice. |
| Turn "6 hours" into a volume without a flow | The volume is UNKNOWN. |
| Change MS6's record or MS4's plan | They are copies. The owners are MS6 and MS4. |

## 6. Data model and ownership

MS5 owns seven tables. Types are PROPOSED.

**Table `water_source`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID |
| `farmId`, `ownerSub` | UUID, text | yes | The farm (ID only) and the owner from the token |
| `name` | text | yes | "Basin near Plot A", "Canal turn" |
| `hasStorage` | true/false | yes | True if water can be kept for later days |
| `capacityM3` | decimal | no | Size of the basin. `null` if unknown or no storage |
| `flowLps` | decimal | no | Declared flow of the supply, litres per second. `null` if unknown |

MVP rule (ASSUMED): one source per farm. The screen says: "Only the source you entered is counted."

**Table `delivery`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id`, `sourceId` | UUID | yes | ID and source |
| `expectedDate` | local date | yes | When the turn should come |
| `expectedVolumeM3` | decimal | no | `null` if unknown |
| `receivedDate` | local date | no | Empty until the farmer confirms |
| `receivedVolumeM3` | decimal | no | Declared, or computed from duration and flow, or `null` |
| `durationMin`, `flowLps` | decimal | no | What the farmer knows about the received turn |
| `volumeKind` | DECLARED, ESTIMATED, UNKNOWN | yes | How the received volume is known |

**Table `storage_reading`**: `id`, `sourceId`, `readAt` (UTC time), `volumeM3` (required), kind DECLARED.

**Table `plan_day_copy`** (from MS4's event): `planId`, `revision`, `farmId`, `plotId`, `ownerSub`, `date`, `cropUseM3`, `grossM3` (may be `null`).

**Table `recorded_use_copy`** (from MS6's event): `recordId`, `farmId`, `plotId`, `ownerSub`, `date`, `volumeM3` (may be `null`), `volumeKind`.

**Table `processed_event`**: `eventId` with a unique rule.

**Table `scenario_budget`**: `id`, `plantingId`, `farmId`, `ownerSub`, the three scenarios by month as received from MS4, `createdAt`.

**Unknown data.** An unknown volume is `null` with `UNKNOWN`. A reading typed by the farmer is DECLARED, never "measured".

## 7. API contract

All endpoints are PROPOSED. They do not exist in a repository yet. All need a JWT.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `POST /api/v1/water-sources` | Declare the farm's source | Front end | 201 | 400, 401, 403, 409, 503 |
| `POST /api/v1/water-deliveries` | Enter an expected delivery | Front end | 201 | 400, 401, 403, 404 |
| `PATCH /api/v1/water-deliveries/{id}/received` | Confirm a delivery: date, and volume or duration and flow | Front end | 200 | 400, 401, 403, 404 |
| `POST /api/v1/storage-readings` | Enter a basin reading | Front end | 201 | 400, 401, 403, 404, 422 |
| `GET /api/v1/water-supply-status?farmId=` | Deliveries with lateness; stock projection if storage | Front end | 200 | 401, 403, 404 |
| `GET /api/v1/seasonal-water-budget?plantingId=&months=` | Low, typical, high demand by month, next to declared access | Front end | 200 | 400, 401, 403, 404 |

The `PATCH`, the readings endpoint and the status endpoint are small additions to v1 (file 00, section 7).

**Exchange 1: supply status of a basin owner** (ILLUSTRATIVE / NOT EXECUTED)

```
GET /api/v1/water-supply-status?farmId=9e2b0000-0000-4000-8000-000000000003
Authorization: Bearer <Ahmed's token>
```

```
200 OK

{ "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "source": { "name": "Basin near Plot A", "hasStorage": true, "capacityM3": 200 },
  "deliveries": [
    { "expectedDate": "2027-07-08", "expectedVolumeM3": 100.0,
      "receivedDate": null, "status": "EXPECTED" } ],
  "storageProjection": {
    "status": "PROJECTED", "resultKind": "ESTIMATED",
    "reading": { "volumeM3": 150.0, "readAt": "2027-07-05T05:30:00Z", "kind": "DECLARED" },
    "confirmedOnly": { "lastCoveredDate": "2027-07-07", "firstUncoveredDate": "2027-07-08" },
    "withExpected":  { "lastCoveredDate": "2027-07-10", "firstUncoveredDate": "2027-07-11" },
    "assumedDays": 0 },
  "notes": [ "Only the source you entered is counted.",
             "This projection is true only if your entries are true." ] }
```

**Exchange 2: supply status without storage** (ILLUSTRATIVE / NOT EXECUTED)

```
200 OK

{ "farmId": "5d7a0000-0000-4000-8000-000000000021",
  "source": { "name": "Canal turn", "hasStorage": false },
  "deliveries": [
    { "expectedDate": "2027-07-08", "receivedDate": "2027-07-10", "daysLate": 2,
      "durationMin": 360, "flowLps": null,
      "receivedVolumeM3": null, "volumeKind": "UNKNOWN", "status": "RECEIVED" } ],
  "storageProjection": null,
  "plannedDemandContext": { "from": "2027-07-05", "to": "2027-07-11",
                            "grossM3": 268.33, "resultKind": "ESTIMATED" },
  "notes": [ "No storage declared: no balance and no run-out date are shown.",
             "The planned demand is shown for context only." ] }
```

There is no field named balance, depletion, enough, short or cover in this answer.

## 8. Request flow

```mermaid
sequenceDiagram
    participant B as Browser
    participant G as Gateway
    participant M5 as MS5
    participant M1 as MS1
    participant M4 as MS4
    participant D as supply_db
    participant Q as RabbitMQ
    B->>G: POST /api/v1/water-sources + token
    G->>M5: same request + token
    M5->>M1: GET /internal/farms/{farmId}/access + token
    M1-->>M5: allowed
    M5->>D: save source with ownerSub
    M5-->>B: 201
    Q-->>M5: water.plan.created (daily values)
    M5->>D: save eventId + plan day copies (one transaction)
    Q-->>M5: irrigation.recorded
    M5->>D: save eventId + recorded use copy (one transaction)
    B->>G: GET /api/v1/seasonal-water-budget + token
    G->>M5: same request + token
    M5->>M4: POST /internal/water-estimates/season (LOW, TYPICAL, HIGH) + token
    M4-->>M5: months with demand, farmId, plotId
    M5-->>B: scenarios next to declared access
```

Every arrow:

| Sender → receiver | What is sent | Why | If it fails |
|---|---|---|---|
| MS5 → MS1 | Farm ID and the user's token | Only the owner may declare a source | 503; nothing is created |
| RabbitMQ → MS5 | Plan events from MS4 | MS5 keeps the planned days | The message waits in the queue; the copy is late, not lost |
| RabbitMQ → MS5 | Record events from MS6 | MS5 keeps the recorded use | Same |
| MS5 → MS4 | Planting ID, scenario, months, the user's token | Only MS4 may compute crop water | The scenario shows "unavailable"; an older saved budget is shown with its date |

**Who authorizes?** For writes on a new source: MS1. After that, MS5 compares the token's `sub` with `ownerSub` on its own rows. Event copies carry the `ownerSub` of the event. For the season budget, MS4 and MS3 refuse a planting that is not the user's.

**No circle.** MS5 calls MS4 by REST. MS4 never calls MS5; it only publishes events.

Timeouts (ASSUMED): 3 seconds to connect, 5 seconds to read. The season call asks MS4 three times; do it one after the other and stop at the first failure.

## 9. Events (asynchronous messages)

**MS5 consumes. MS5 publishes nothing.**

| Queue (PROPOSED) | Routing keys | From | What MS5 does |
|---|---|---|---|
| `ms5.water-plan` | `water.plan.created`, `water.plan.revised` | MS4 | Saves one `plan_day_copy` per day |
| `ms5.irrigation-recorded` | `irrigation.recorded` | MS6 | Saves one `recorded_use_copy` |

Exchange: `aquawise.events`. The JSON shapes are in file 00, section 4.

**Rules for the consumer**

1. Open a database transaction. Insert the `eventId` into `processed_event`. Insert or update your copies. Commit. **Then** confirm the message.
2. If the `eventId` already exists: do nothing, confirm the message. This is "idempotent": doing it twice changes nothing.
3. Plan events: if a copy with the same `planId` and a **higher** `revision` exists, ignore the event. If the event is higher, replace the days of that plan.
4. Record events: if `volumeM3` is `null`, save it as UNKNOWN. Do not write 0.
5. If saving fails, do not confirm. RabbitMQ will deliver the message again.

**Tests:** chapter 14, tests 7 to 9.

## 10. Business logic

MS5 owns four pieces of logic. None of them is a crop formula.

**Logic 1: lateness.** `daysLate = receivedDate − expectedDate`. If not received and today is after the expected date: "not received, N days overdue".

**Logic 2: volume of a received delivery.**

| The farmer knows | Volume | Label |
|---|---|---|
| The volume | That number | DECLARED |
| Duration **and** flow | `durationMin × 60 × flowLps ÷ 1000` | ESTIMATED |
| Only the duration | `null` | UNKNOWN |

Example: 6 hours = 360 minutes at 12 L/s: 360 × 60 × 12 ÷ 1,000 = **259.2 m³**. This answers the prediction question of chapter 3. Without the flow, the answer is UNKNOWN.

**Logic 3: stock projection. Only when `hasStorage` is true.**

1. Start from the newest reading. If it is older than 7 days (ASSUMED): status UNKNOWN, ask for a new reading.
2. Go day by day from the reading. Add inflows of that day. Subtract the use of that day.
3. **Use of a day, per plot:** if a record exists for that plot and day (after the reading), use the **recorded** volume. If not, use the **planned** `grossM3`. Never both.
4. A past day with a plan and no record uses the planned value and is counted in `assumedDays`.
5. If two plans cover the same plot and day, the newer plan counts.
6. If a capacity is declared, the stock cannot go above it.
7. Give two results: with **confirmed** inflows only (received deliveries), and with **expected** inflows added.
8. `lastCoveredDate` = last day the stock stays at 0 or above. `firstUncoveredDate` = the next day.

**Worked example (TEACHING EXAMPLE).** Reading 150 m³ on 5 July. Plan 38.33 m³ each day.

| Day | Stock at start | Use | Stock at end |
|---|---|---|---|
| 5 July | 150.00 | 38.33 | 111.67 |
| 6 July | 111.67 | 38.33 | 73.33 |
| 7 July | 73.33 | 38.33 | 35.00 |
| 8 July | 35.00 | 38.33 | below zero |

Confirmed only: last covered 7 July, first uncovered 8 July. With the expected 100 m³ on 8 July: the stock lasts through 10 July; first uncovered 11 July.

**The double-count trap.** Ahmed records 36 m³ on 5 July. For that day the use is 36. A wrong program would subtract 36 + 38.33 = 74.33.

**Logic 4: no storage.** Show deliveries, lateness and volume (or UNKNOWN). Show the planned demand of the same days as a separate line "for context". Compute no balance, no ratio, no date.

**Logic 5: season scenarios.** Ask MS4 for LOW, TYPICAL and HIGH. Show the three demand numbers per month. Next to them, show what the farmer declared: the last reading, and expected deliveries of that month (sum of known volumes, and how many have an unknown volume).

**What the results do NOT prove.**

- A projection is true only if the reading, the deliveries and the plan are true. It is "conditional".
- "Low, typical, high" are past years. They are planning scenarios, not a weather prediction.
- For a farm without storage, a delivered volume next to a demand number does not say the crop had enough. The soil's state is unknown.

**Edge cases**

1. A plan day has `grossM3 = null` (no efficiency declared): the projection status is UNKNOWN with `missing: ["efficiencyFraction"]`.
2. The farmer irrigates from a second source: his records lower the basin on screen although the basin was not used. The note "Only the source you entered is counted" must be visible.

## 11. Proposed project layout

All paths are PROPOSED. They are not paths of an existing repository.

```
ms5-water-budget/
  pom.xml                      # list of libraries (use the workshop versions)
  Dockerfile                   # how to build the box for this service
  src/main/java/tn/esprit/aquawise/supply/
    controller/                # receives HTTP requests, returns status codes
    dto/                       # JSON shapes that go in and out, with validation
    service/                   # the business rules; no HTTP here
    repository/                # reads and writes ONLY supply_db
    entity/                    # Java classes saved as table rows
    client/                    # small interfaces to call other services
    messaging/                 # event publisher or consumer (only if chapter 9 says so)
    config/                    # security, clients, settings
  src/main/resources/
    application.yml            # name of the service, link to Config Server
  src/test/java/tn/esprit/aquawise/supply/   # tests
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

For MS5, add one paper: the two example answers of chapter 7 (with storage, without storage). The difference between them is your main defense point.

## 13. Implementation steps AFTER approval

Start this chapter only after the design is approved. Each step is small. Write down the **real** output you see. Never copy an "expected" output into a report as if it happened.

| # | You start with | Small action | Evidence you should see | If it fails |
|---|---|---|---|---|
| 1 | A laptop | Install the tools of the workshops: Java, Git, Docker, an editor. | `java -version` prints a version. | Use the version of the workshops. Ask the team. |
| 2 | The workshop versions of Spring Boot and Spring Cloud | Create an empty Spring Boot project named `ms5-water-budget`. Add: web, validation, JPA, database driver, Eureka client, Config client, security resource server, Swagger. | The project starts and prints "Started". | Read the first error line. Most often two versions do not match. |
| 3 | The empty project | Add `GET /hello` that returns a short text. | The browser shows the text. | Check the port and the controller annotation. |
| 4 | A running database | Connect to your own database `supply_db`. | The service starts without a database error. | Check the address, the user and the password. |
| 5 | Chapter 6 | Write the first entity and its repository. | A test saves one row and reads it back. | Compare field names with chapter 6. |
| 6 | Chapter 7 | Write the first endpoint with a DTO and validation. | 201 for good JSON, 400 for bad JSON. | Check the validation annotations on the DTO. |
| 7 | A JWT from Keycloak | Protect the endpoints. Read `ownerSub` from the token. | No token gives 401. Another user gives 403. | Check the issuer address (file 00, section 5.4, and the JWT guide). |
| 8 | Eureka and Config Server running | Register the service. Read settings from Config Server. | The service appears on the Eureka page. | Check the service name and the Config Server address. |
| 9 | The Gateway | Add your routes from file 00, section 6. | The same request works through the Gateway. | Check the path pattern. Do not add `/internal/`. |
| 10 | The event JSON files from Students 4 and 6 | Write the projection as a plain function that takes lists of days. Then write the two consumers with the `processed_event` table. | The same message sent twice leaves one row. The table of chapter 10 comes out of your function. | Send a hand-written message from the RabbitMQ management page. Read your log. |
| 11 | Example answers of MS1 and MS4 | Add the client for the farm check and the client for the seasonal estimate. Forward the token. | With MS4 stopped: the budget says "scenario unavailable"; nothing is computed locally. | Check that no formula with Kc or ET0 exists in your code. |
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

"Unit" = one rule tested alone. "Integration" = your service with its database, a token, fake MS1 and MS4, and hand-written messages. "Demo" = shown live.

| # | Kind | Scenario | Expected |
|---|---|---|---|
| 1 | Unit | Reading 150 m³ on 5 July; plan 38.33 a day; no inflow | Last covered 7 July; first uncovered 8 July |
| 2 | Unit | Test 1 plus expected 100 m³ on 8 July | Confirmed only: 8 July. With expected: first uncovered 11 July |
| 3 | Unit | Test 1 plus a record of 36 m³ on 5 July | That day counts 36, not 74.33 |
| 4 | Unit | Capacity 200 m³; stock 180; confirmed inflow 100 | Stock becomes 200, not 280 |
| 5 | Unit | Reading 8 days old | Status UNKNOWN |
| 6 | Unit | Source without storage | `storageProjection` is `null`; the answer has no balance, date, ratio, "enough" or "short" |
| 7 | Integration | The same `eventId` delivered twice | One set of rows |
| 8 | Integration | Revision 1 arrives after revision 2 | Revision 2 stays |
| 9 | Integration | Record event with `volumeM3: null` | Saved as UNKNOWN, not 0 |
| 10 | Unit | 360 minutes, no flow | Volume `null`, kind UNKNOWN |
| 11 | Unit | 360 minutes at 12 L/s | 259.2 m³, kind ESTIMATED |
| 12 | Unit | Expected 8 July, received 10 July | `daysLate` 2 |
| 13 | Integration | Second user reads Ahmed's supply status | 403 |
| 14 | Integration | MS4 does not answer the season call | 200 with "scenario unavailable"; no local calculation |
| 15 | Demo | Mark the delivery as received 2 days late | The page shows "2 days late" |

## 15. Failure and security scenarios

| What breaks | What the user sees | What MS5 does | No data leak because |
|---|---|---|---|
| MS4 is down | "Season scenario unavailable now" (and an older one with its date, if saved) | Computes nothing itself | — |
| MS1 is down | "Cannot check the owner now" (503) on creating a source | Creates nothing | No check, no action |
| RabbitMQ is down | "Plan copy may be late" with the time of the last update | Reads its last copies | — |
| Reading too old | "Unknown: please enter a new reading" | Gives no projection | — |
| Wrong owner | 403 | Refuses | The answer has no supply data |
| Duplicate event | Nothing visible | Ignores it | — |

## 16. Your work, and what you hand to teammates

**You give to teammates**

| Artifact | For whom |
|---|---|
| The two status answers (with and without storage) | Front-end owner |
| The list of fields you read in each event | Students 4 and 6 |
| The request you send to MS4's seasonal endpoint | Student 4 |
| A hand-written test message for each queue | Students 4 and 6, for joint tests |
| Your OpenAPI file | Everyone |

**Tell the others BEFORE you change:** which event fields you need, the queue names, the 7-day limit, or the words used on the supply page.

## 17. Safe extensions

**A. Easy, inside MS5 only**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| A delivery history with average lateness | Low | Evidence for the farmer | None | MS5 | New read-only endpoint |
| "What if my next delivery is N days late?" for basin owners | Low | Good demo | Misread as a prediction | MS5 | Label it "what if" |
| Reminder on the page: "last reading 6 days ago" | Low | Fresher data | None | MS5 | New field |

**B. Needs a contract discussion**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| A "from another source" mark on irrigation records | Low | Correct basin use | New event field | MS6 | Optional field; default false |
| Several sources per farm | Medium | Real farms | Which record lowers which basin? | MS6 | Add `sourceId` to records first |
| Season budget for a crop not yet planted | Medium | Compare crops by water | New endpoints upstream | MS3, MS4 | New endpoint; old one stays |

**C. Needs team and professor approval**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| A real meter or sensor on the basin | High | True readings | Hardware; out of scope | MS5 | New kind "MEASURED" only with a real device |
| Notifications by e-mail or SMS | Medium | Timely warning | False alarms; new service | Team | Keep page warnings as the base |
| A "sufficiency" verdict for farms without storage | High | Looks useful | Needs a soil water balance nobody has | MS2, MS3, MS4 | Do not add without the science |

## 18. Five-minute defense

**Script (about five minutes, simple English)**

"My service is MS5, Seasonal Water Budget and Supply. The problem: knowing the crop's need is not enough. The farmer must know what water he can reach and when.

It has its own database, `supply_db`: sources, deliveries, readings, and copies of plans and records.

There are two kinds of farmers. One has a basin. For him I project the stock day by day and say: if your entries are right, the basin covers the plan until this date. The other irrigates directly on his turn. For him I show only dates, lateness and volume if known. I show no balance, because there is no stored water.

One REST call: I ask MS4 for the season scenarios. I never compute crop water myself.

Two events: I consume the plan event from MS4 and the record event from MS6. I save the event ID first, so a duplicate changes nothing.

One failure: if the farmer knows only 'six hours' and no flow, the volume is unknown. I do not guess.

My tests: the basin example, the double-count trap, a duplicate event, an old revision, a source without storage.

Why not another design? If I computed crop water too, MS4 and I could disagree."

**Ten questions you may get**

1. What is the difference between need and access?
2. Why is there no balance for a farm without storage?
3. What does "conditional" mean in your projection?
4. How do you avoid counting water twice?
5. What do you do when an event arrives twice?
6. What if revision 1 arrives after revision 2?
7. Is "low, typical, high" a forecast?
8. Why do you call MS4 and not compute?
9. Six hours of water: how many cubic metres?
10. What if the farmer uses a second source?

**Model answers**

1. Need is what the crop would use; MS4 computes it. Access is what the farmer can reach; I record it.
2. Water that is not stored cannot be "left". A balance would be an invented number.
3. It is true only if the reading, the deliveries and the plan are true.
4. For one plot and one day, a record replaces the plan. Never both.
5. The event ID is already in my table, so I do nothing and confirm.
6. I keep revision 2 and ignore the older one.
7. No. They are past years, used as planning scenarios.
8. One formula, one owner. MS4 owns it.
9. Unknown without the flow. With 12 litres per second: 259.2 m³.
10. The page says only the entered source is counted. More sources are a later extension.

## 19. Definition of Done

You are done when you can show each line, with real evidence from your own laptop.

- [ ] The service starts with one command and answers `GET /hello`.
- [ ] It uses only its own database `supply_db`.
- [ ] Every endpoint of chapter 7 exists and is in Swagger UI (screenshot).
- [ ] Good input gives 200 or 201. Bad input gives 400 or 422. No token gives 401. Another user gives 403.
- [ ] The tests of chapter 14 run. You keep the real output.
- [ ] The service is in Eureka, reads Config Server, and works through the Gateway.
- [ ] The service runs in Docker Compose with the others.
- [ ] Your commits are regular and carry your name.
- [ ] The README says how to run and test the service.
- [ ] You did not read or write another service's database.
- [ ] You can say the sentence at the end of this chapter without notes.
- [ ] The basin example of chapter 10 passes as an automatic test, with and without the record.
- [ ] A source without storage never returns a balance, a date or a verdict word (show the JSON).
- [ ] A duplicate message leaves your tables unchanged (show the row counts before and after).
- [ ] Your code contains no Kc and no ET0.

**Say it without notes:** "My service solves the question 'what water can this farmer reach, and when?'. It receives sources, deliveries and readings from the farmer, plan days from MS4's event and recorded use from MS6's event. It stores them in its own database. It sends lateness, a conditional stock projection for basin owners, and low, typical and high season scenarios that it asks from MS4. It uses Spring Boot, OpenFeign and RabbitMQ. If MS4 fails, the scenario shows 'unavailable'; MS5 never computes crop water itself."

## 20. Sources, assumptions, open decisions, handoff

**Sources**

| Source | Status |
|---|---|
| Official mini-project presentation (13 slides) | VERIFIED, read on 16 November 2026 |
| Official module sheet | VERIFIED, read on 16 November 2026 |
| Team proposal "AquaWise Technical Architecture Proposal v1" | Read in full. PROPOSED, not approved. |
| Professor's messages to the team; team repository | NOT SEEN by the author |
| Vendor pages listed in file 00, section 13 | VERIFIED on the dates given there |

**Extra sources for MS5**

| Source | Status |
|---|---|
| FAO irrigation scheme operation, rotational delivery, https://www.fao.org/4/X5647E/x5647e09.htm | VERIFIED on 14 November 2026: in rotation, farmers get water at a set time in a set quantity. The page says nothing about storage on the farm |
| Survey of oasis farmers near Gabès, https://www.frontiersin.org/journals/sustainable-food-systems/articles/10.3389/fsufs.2025.1623641/full | VERIFIED on 14 November 2026: longer and longer waits between water turns were reported |
| RabbitMQ reliability, https://www.rabbitmq.com/docs/reliability | VERIFIED: confirm a message only after the work is done; duplicates are possible |

**Assumptions (ASSUMED)**

- One source per farm. Reading limit 7 days. A past day without a record uses the plan.
- A newer plan replaces an older one on shared days.

**Open decisions**

- Team: accept the three added endpoints (file 00, section 7)?
- Team: which farmer comes first in the demo, with a basin or without? Does a typical farmer know the flow?
- Professor: is a scenario from past years accepted as the "prediction" part?

**Handoff to the next student.** Student 6 (MS6) publishes the record event you consume. Agree together on the meaning of `volumeM3: null` before either of you codes.

**This handbook is a proposed plan. It is not deployed code. No output in it was produced by running a program.**

## Self-test

Try to answer before you look at the answer key below.

1. Who computes the crop's water need?
2. A farm has no storage. May MS5 show "water runs out on 9 July"?
3. A day has a plan of 38.33 m³ and a record of 36 m³. How much use does MS5 count?
4. Six hours of water, flow unknown. What is the volume?
5. The same event arrives twice. What happens?
6. What are "low, typical, high"?

## Answer key

1. MS4. MS5 asks MS4.
2. No. Without storage there is no balance and no run-out date.
3. 36 m³. The record replaces the plan for that day.
4. UNKNOWN (`null`).
5. The second one is ignored, because its `eventId` is already saved.
6. Scenarios built from past years. They are not a prediction.
