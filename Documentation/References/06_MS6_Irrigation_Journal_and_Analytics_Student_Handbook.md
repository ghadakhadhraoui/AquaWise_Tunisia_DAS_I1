# MS6 — Irrigation Journal and Analytics — Student Handbook

## 1. Cover

| | |
|---|---|
| Service | MS6 "Irrigation Journal & Analytics" |
| Owner | Student 6 (name: to assign) |
| Technology | Java and Spring Boot (use the versions of the course workshops) |
| Own database | `journal_db` (PROPOSED: MySQL. The official deck lists H2 and MySQL.) |
| Status | **PROPOSAL. NOT YET APPROVED by the professor. NOT implemented.** |
| Source | Team proposal v1; official mini-project presentation and module sheet |
| Last check of sources | 16 November 2026 |
| Read together with | `00_AquaWise_Shared_Integration_Rules.md` |

> **Today I can do:** Compute by hand: 120 minutes of irrigation at 5 litres per second. How many cubic metres? (120 × 60 × 5 ÷ 1,000.) Then write what you would store if the farmer knew only "120 minutes".

> **No one should modify this contract without notifying:** Student 5 (MS5 consumes your event), Student 4 (you consume the plan event), Students 1 and 2 (you call them), and the owner of the Python service.

Status words (VERIFIED, PROPOSED, ASSUMED, TEACHING EXAMPLE and others) are explained at the top of file 00.

## 2. Simple explanation

**The farmer's problem.** A plan is only a plan. Ahmed wants to write down what he really did, and see where it was very different. Today he keeps this in his head or in a notebook.

**What we build.** MS6 is Ahmed's irrigation notebook, with a simple comparison:

1. He **records** each irrigation: the day, and the volume or the minutes and the flow.
2. MS6 keeps a **copy of the planned days** that MS4 announced.
3. MS6 shows **plan and record side by side**, and marks days with a large difference.
4. Optional: Ahmed uploads a **leaf photo**. MS6 passes it to the shared Python service and shows the answer.

**Two words you must not mix.**

| Word | Meaning | Label |
|---|---|---|
| Estimate (plan) | What the formula of MS4 says the crop would use | ESTIMATED |
| Record | What the farmer says he applied | DECLARED, or ESTIMATED from minutes and flow, or UNKNOWN |

Neither is "measured". There is no meter.

**What the farmer sees.** A table per day: planned, recorded, difference. A mark on unusual days with the words "cause unknown". Never "water saved". Never "leak detected".

## 3. Story of Ahmed

All values here are a TEACHING EXAMPLE.

1. **Event.** MS4 announces the plan for Plot A: 38.33 m³ per day, 5 to 11 July. MS6 saves its copy.
2. **Input.** On 5 July Ahmed records: Plot A, 120 minutes, flow 5 litres per second.
3. **Result.** MS6 computes 120 × 60 × 5 ÷ 1,000 = **36 m³**, label ESTIMATED (from declared values). It saves the record and publishes `irrigation.recorded`.
4. **Result.** The comparison for 5 July: planned 38.33, recorded 36.00, difference −2.33 m³ (−6%). No mark: the difference is small.
5. **Input.** On 6 July Ahmed records 60 m³ and writes the note "pressure was low, left it running longer".
6. **Result.** Planned 38.33, recorded 60.00, difference +21.67 m³ (+57%). MS6 marks the day: "more than planned; cause unknown". It shows Ahmed's note and the weather of that day from MS2 as context.
7. **Input.** On 7 July Ahmed records "90 minutes" and no flow for Plot B.
8. **Result.** Volume UNKNOWN. MS6 saves the record. It makes no comparison for that record and does not write 0.

Tiny prediction question: on 6 July, may MS6 write "the low pressure caused the difference"? (Answer in chapter 10.)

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

- Irrigation records typed by the farmer.
- Copies of planned days, from MS4's event.
- The day-by-day comparison and the marks on unusual days.
- The record event for MS5.
- Optional: passing a leaf photo to the Python service and saving the answer (no image is kept).

**Out of scope**

- Computing the plan (MS4). Water sources and basins (MS5). Weather storage (MS2).
- Saying **why** a day was different.
- Saying how much water was "saved".
- Running the image model. MS6 only passes the photo on.

**What NOT to do. Each line would damage a teammate's work.**

| Do not | Why it hurts |
|---|---|
| Recompute the plan when a copy is missing | Only MS4 (Student 4) computes. Show "no plan for this day". |
| Lower a basin volume | Basins belong to MS5 (Student 5). Send the event; MS5 decides. |
| Send `volumeM3: 0` when the volume is unknown | MS5 would believe no water was used. Send `null` and UNKNOWN. |
| Write "saved 2.33 m³" | Less water can also mean a thirsty crop. It is not a saving. |
| Write "leak" or "pump fault" | MS6 sees numbers, not pipes. The cause is unknown. |
| Let a leaf result change a plan or a record | The photo feature is separate from water. |
| Change the record event alone | MS5's consumer breaks. |

## 6. Data model and ownership

MS6 owns four tables. Types are PROPOSED.

**Table `irrigation_record`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | The `recordId` |
| `plotId`, `farmId`, `ownerSub` | UUID, UUID, text | yes | From MS1's access answer and the token |
| `date` | local date | yes | Day of the irrigation, zone `Africa/Tunis` |
| `volumeM3` | decimal | no | `null` if unknown |
| `durationMin`, `flowLps` | decimal | no | What the farmer knows |
| `volumeKind` | DECLARED, ESTIMATED, UNKNOWN | yes | How the volume is known (rule in chapter 10) |
| `note` | text | no | Free words: "pressure was low" |
| `published` | true/false | yes | False until the event is sent |
| `createdAt` | UTC time | yes | When |

MVP rule (ASSUMED): a record is not edited after saving. A mistake is corrected by a new record with a note.

**Table `plan_day_copy`** (from MS4's event): `planId`, `revision`, `plotId`, `farmId`, `ownerSub`, `date`, `cropUseM3`, `grossM3` (may be `null`).

**Table `processed_event`**: `eventId` with a unique rule.

**Table `leaf_check`** (only if the photo feature is approved)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id`, `plotId`, `ownerSub` | UUID, UUID, text | yes | Who asked, for which plot |
| `cropCode` | text | yes | The crop the farmer says is on the photo |
| `status` | CLASSIFIED, UNCERTAIN, UNSUPPORTED_CROP, INVALID_IMAGE | yes | From the Python service |
| `topClass`, `confidence` | text, decimal | no | Only when CLASSIFIED |
| `modelName`, `modelVersion` | text | yes | Which model answered |
| `createdAt` | UTC time | yes | When |

The image itself is **not** stored in the MVP.

**Unknown data.** Unknown volume is `null` with `UNKNOWN`. A day without a record has no row; it is not a record of 0.

## 7. API contract

All endpoints are PROPOSED. They do not exist in a repository yet. All need a JWT.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `POST /api/v1/irrigation-records` | Save one irrigation; publish the event | Front end | 201 | 400, 401, 403, 404, 503 |
| `GET /api/v1/irrigation-records?plotId=&from=&to=` | My records | Front end | 200 | 401, 403 |
| `GET /api/v1/irrigation-analytics?plotId=&from=&to=` | Plan and record per day, with marks | Front end | 200 | 400, 401, 403 |
| `POST /api/v1/leaf-checks` | Upload a leaf photo; pass it to Python; show the answer | Front end | 201 | 400, 401, 403, 413, 415, 503 |

The `GET` list is a small addition to v1 (file 00, section 7).

**Exchange 1: record an irrigation** (ILLUSTRATIVE / NOT EXECUTED)

```
POST /api/v1/irrigation-records
Authorization: Bearer <Ahmed's token>

{ "plotId": "c41d0000-0000-4000-8000-000000000007",
  "date": "2027-07-05", "durationMin": 120, "flowLps": 5, "note": "" }
```

```
201 Created

{ "id": "aa010000-0000-4000-8000-000000000099",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "date": "2027-07-05", "durationMin": 120, "flowLps": 5,
  "volumeM3": 36.0, "volumeKind": "ESTIMATED",
  "volumeNote": "Computed from declared minutes and declared flow." }
```

If the body has only `"durationMin": 90`: the answer has `"volumeM3": null, "volumeKind": "UNKNOWN"`.

**Exchange 2: analytics** (ILLUSTRATIVE / NOT EXECUTED)

```
GET /api/v1/irrigation-analytics?plotId=c41d0000-0000-4000-8000-000000000007&from=2027-07-05&to=2027-07-06
Authorization: Bearer <Ahmed's token>
```

```
200 OK

{ "plotId": "c41d0000-0000-4000-8000-000000000007",
  "thresholds": { "percent": 30, "minM3": 5 },
  "days": [
    { "date": "2027-07-05", "plannedGrossM3": 38.33, "recordedM3": 36.0,
      "differenceM3": -2.33, "differencePercent": -6, "flag": null },
    { "date": "2027-07-06", "plannedGrossM3": 38.33, "recordedM3": 60.0,
      "differenceM3": 21.67, "differencePercent": 57, "flag": "MORE_THAN_PLAN",
      "cause": "UNKNOWN",
      "context": { "farmerNote": "pressure was low, left it running longer",
                   "weather": { "et0Mm": 6.4, "rainMm": 0.0, "dataKind": "ESTIMATED",
                                "provider": "Open-Meteo" } } }
  ],
  "note": "A flag shows a large difference. It does not explain it and it is not a saving." }
```

## 8. Request flow

```mermaid
sequenceDiagram
    participant B as Browser
    participant G as Gateway
    participant M6 as MS6
    participant M1 as MS1
    participant M2 as MS2
    participant P as Python service
    participant D as journal_db
    participant Q as RabbitMQ
    Q-->>M6: water.plan.created (daily values)
    M6->>D: save eventId + plan day copies (one transaction)
    B->>G: POST /api/v1/irrigation-records + token
    G->>M6: same request + token
    M6->>M1: GET /internal/plots/{id}/access + token
    M1-->>M6: allowed, farmId
    M6->>D: save record
    M6-->>B: 201 record
    M6->>Q: irrigation.recorded
    B->>G: GET /api/v1/irrigation-analytics + token
    G->>M6: same request + token
    M6->>M2: GET /internal/weather/daily (only for flagged days) + token
    M2-->>M6: ET0, rain of those days (or no answer)
    M6-->>B: plan, record, difference, flags, context
    B->>G: POST /api/v1/leaf-checks (photo) + token
    G->>M6: same request + token
    M6->>P: POST /predict-leaf (photo, crop code)
    P-->>M6: class, confidence, status
    M6-->>B: result with limits
```

Every arrow:

| Sender → receiver | What is sent | Why | If it fails |
|---|---|---|---|
| RabbitMQ → MS6 | Plan events from MS4 | MS6 needs the planned days to compare | The message waits; the comparison shows "no plan yet" |
| MS6 → MS1 | Plot ID and the user's token | Only the owner may record for a plot | 503; the record is not created |
| MS6 → RabbitMQ | The record event | MS5 keeps the recorded use. MS6 does not wait | The record stays saved with `published = false`; send later |
| MS6 → MS2 | Place and past dates, the user's token | Weather context for a flagged day | The comparison is shown without weather |
| MS6 → Python | The photo and the crop code. No user name | The farmer waits for the result | 503 for the leaf check only |

**Who authorizes?** MS1 for a new record. For reading, MS6 compares the token's `sub` with `ownerSub` on its rows. The Python service is reachable only from inside the Docker network; the browser can never call it.

Timeouts (ASSUMED): 3 seconds to connect, 5 seconds to read; 20 seconds to read for the Python call, because a model can be slow on a laptop.

## 9. Events (asynchronous messages)

**MS6 consumes one kind of event and publishes one.**

| Role | Routing key | Queue (PROPOSED) | Other side |
|---|---|---|---|
| Consumer | `water.plan.created`, `water.plan.revised` | `ms6.water-plan` | MS4 publishes |
| Publisher | `irrigation.recorded` | — (MS5 owns `ms5.irrigation-recorded`) | MS5 consumes |

Exchange: `aquawise.events`. Both JSON shapes are in file 00, section 4. The record event, in short:

```json
{ "eventId": "...", "eventType": "IrrigationRecorded", "schemaVersion": 1,
  "recordId": "...", "ownerSub": "...", "farmId": "...", "plotId": "...",
  "date": "2027-07-05", "volumeM3": 36.0, "volumeKind": "ESTIMATED" }
```

**Rules as a consumer**

1. One transaction: insert the `eventId` into `processed_event`, insert the plan days, commit. Then confirm the message.
2. `eventId` already there: do nothing, confirm. A plan day is never stored twice.
3. Same `planId` with a lower `revision` than your copy: ignore.

**Rules as a publisher**

1. Publish after the record is saved. Set `published = true` after sending.
2. Unknown volume: `"volumeM3": null, "volumeKind": "UNKNOWN"`. Never 0.
3. Saving and publishing are two steps. A small job may send unpublished records again. So MS5 may see a duplicate; the `eventId` protects it.

**Tests:** chapter 14, tests 5 to 8.

## 10. Business logic

**Logic 1: the volume of a record.**

| The farmer gives | Volume | Label |
|---|---|---|
| A volume | That number | DECLARED |
| Minutes **and** flow | `durationMin × 60 × flowLps ÷ 1000` | ESTIMATED |
| Only minutes | `null` | UNKNOWN |

Worked example: 120 minutes at 5 L/s → 120 × 60 × 5 = 36,000 litres = **36 m³**. The formula is used only when the flow is known.

**Logic 2: the comparison of a day.** For one plot and one day:

- `planned` = the `grossM3` of the newest plan for that day (if `grossM3` is `null`, use `cropUseM3` and say so).
- `recorded` = the sum of the records of that day with a known volume.
- `difference = recorded − planned`. `percent = difference ÷ planned × 100`.

**Logic 3: the flag (ASSUMED thresholds; make them settings).** A day is flagged when the difference is larger than 30% of the plan **and** larger than 5 m³.

| Flag | When |
|---|---|
| `MORE_THAN_PLAN` | Recorded is much higher |
| `LESS_THAN_PLAN` | Recorded is much lower |
| `PLAN_WITHOUT_RECORD` | The day is past, a plan exists, no record |
| `RECORD_WITHOUT_PLAN` | A record exists, no plan for that day |
| `VOLUME_UNKNOWN` | A record exists, but its volume is unknown; no comparison |

**Worked example (TEACHING EXAMPLE).**

| Day | Planned | Recorded | Difference | Percent | Flag |
|---|---|---|---|---|---|
| 5 July | 38.33 | 36.00 | −2.33 | −6% | none |
| 6 July | 38.33 | 60.00 | +21.67 | +57% | MORE_THAN_PLAN |

**Logic 4: context, not cause.** For a flagged day, MS6 shows the farmer's note and the weather of that day from MS2. The field `cause` is always `UNKNOWN`. This answers the prediction question of chapter 3: no. MS6 shows Ahmed's note about pressure; it does not say the pressure was the cause.

**What the result does NOT prove.**

- A lower record is not "water saved". The crop may have had too little.
- A higher record is not a "leak". The day may have been hotter, or the flow value may be wrong.
- The record is what the farmer typed. The plan is an estimate. Both can be wrong.

**Edge cases**

1. Two records on the same day for the same plot: add them.
2. A plan revision arrives after the farmer looked at the comparison: the next view uses the new revision. Old flags are computed again, not stored for ever.

## 11. Proposed project layout

All paths are PROPOSED. They are not paths of an existing repository.

```
ms6-irrigation-journal/
  pom.xml                      # list of libraries (use the workshop versions)
  Dockerfile                   # how to build the box for this service
  src/main/java/tn/esprit/aquawise/journal/
    controller/                # receives HTTP requests, returns status codes
    dto/                       # JSON shapes that go in and out, with validation
    service/                   # the business rules; no HTTP here
    repository/                # reads and writes ONLY journal_db
    entity/                    # Java classes saved as table rows
    client/                    # small interfaces to call other services
    messaging/                 # event publisher or consumer (only if chapter 9 says so)
    config/                    # security, clients, settings
  src/main/resources/
    application.yml            # name of the service, link to Config Server
  src/test/java/tn/esprit/aquawise/journal/   # tests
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

For MS6, decide with the team **before Session 4** whether the leaf-photo proxy is in your scope. It is optional. If the team keeps it, your part is small: check the file, pass it on, save the answer.

## 13. Implementation steps AFTER approval

Start this chapter only after the design is approved. Each step is small. Write down the **real** output you see. Never copy an "expected" output into a report as if it happened.

| # | You start with | Small action | Evidence you should see | If it fails |
|---|---|---|---|---|
| 1 | A laptop | Install the tools of the workshops: Java, Git, Docker, an editor. | `java -version` prints a version. | Use the version of the workshops. Ask the team. |
| 2 | The workshop versions of Spring Boot and Spring Cloud | Create an empty Spring Boot project named `ms6-irrigation-journal`. Add: web, validation, JPA, database driver, Eureka client, Config client, security resource server, Swagger. | The project starts and prints "Started". | Read the first error line. Most often two versions do not match. |
| 3 | The empty project | Add `GET /hello` that returns a short text. | The browser shows the text. | Check the port and the controller annotation. |
| 4 | A running database | Connect to your own database `journal_db`. | The service starts without a database error. | Check the address, the user and the password. |
| 5 | Chapter 6 | Write the first entity and its repository. | A test saves one row and reads it back. | Compare field names with chapter 6. |
| 6 | Chapter 7 | Write the first endpoint with a DTO and validation. | 201 for good JSON, 400 for bad JSON. | Check the validation annotations on the DTO. |
| 7 | A JWT from Keycloak | Protect the endpoints. Read `ownerSub` from the token. | No token gives 401. Another user gives 403. | Check the issuer address (file 00, section 5.4, and the JWT guide). |
| 8 | Eureka and Config Server running | Register the service. Read settings from Config Server. | The service appears on the Eureka page. | Check the service name and the Config Server address. |
| 9 | The Gateway | Add your routes from file 00, section 6. | The same request works through the Gateway. | Check the path pattern. Do not add `/internal/`. |
| 10 | The event JSON file from Student 4 | Write the consumer with the `processed_event` table. Then write the publisher for `irrigation.recorded`. | A hand-written plan message creates 7 rows; sent twice, still 7 rows. Your record appears as a message in the RabbitMQ page. | Check the exchange, the routing keys and the queue name of file 00. |
| 11 | Example answers of MS1, MS2 and the Python service | Add the three clients. MS2 and Python are optional paths: when they do not answer, your main answer must still work. | With MS2 stopped: analytics without weather. With Python stopped: 503 only on `/leaf-checks`. | Check that the failure of an optional call is caught. |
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

"Unit" = one rule tested alone. "Integration" = your service with its database, a token, fake MS1, MS2 and Python, and hand-written messages. "Demo" = shown live.

| # | Kind | Scenario | Expected |
|---|---|---|---|
| 1 | Unit | 120 minutes at 5 L/s | 36.0 m³, kind ESTIMATED |
| 2 | Unit | 90 minutes, no flow | Volume `null`, kind UNKNOWN; no 0 anywhere |
| 3 | Unit | Planned 38.33, recorded 36.00 | Difference −2.33, −6%, no flag |
| 4 | Unit | Planned 38.33, recorded 60.00 | +21.67, +57%, `MORE_THAN_PLAN`, cause UNKNOWN |
| 5 | Integration | The same plan event twice | 7 plan rows, not 14 |
| 6 | Integration | Revision 1 after revision 2 | Revision 2 stays |
| 7 | Integration | Save a record | One `irrigation.recorded` message with the same `recordId` |
| 8 | Integration | Save a record with unknown volume | The message has `volumeM3: null`, `volumeKind: UNKNOWN` |
| 9 | Integration | Second user records on Ahmed's plot | 403; no row; no message |
| 10 | Integration | MS1 does not answer | 503; no row; no message |
| 11 | Integration | MS2 does not answer | Analytics returned, `weather: null` for flagged days |
| 12 | Unit | Search every answer for "saved", "saving", "leak" | None found |
| 13 | Integration | Python service stopped | `/leaf-checks` gives 503; records and analytics still work |
| 14 | Unit | Upload a PDF, or a 20 MB image | 415 or 413; nothing is sent to Python |
| 15 | Demo | Record 60 m³ on a 38.33 m³ day | The day is marked, with "cause unknown" |

## 15. Failure and security scenarios

| What breaks | What the user sees | What MS6 does | No data leak because |
|---|---|---|---|
| MS1 is down | "Cannot check the owner now" (503) | Saves no record | No check, no action |
| MS2 is down | The comparison without weather | Continues | — |
| RabbitMQ is down | The record is saved; "sync pending" | Keeps `published = false` | — |
| No plan copy yet | "No plan for this day" | Never computes a plan itself | — |
| Python service is down | "Leaf check unavailable" | Everything else works | The photo is not stored |
| Wrong file type or too large | 415 or 413 | Sends nothing to Python | — |
| Wrong owner | 403 | Refuses | The answer has no records |

Limits for the upload (ASSUMED): JPEG or PNG only, at most 5 MB.

## 16. Your work, and what you hand to teammates

**You give to teammates**

| Artifact | For whom |
|---|---|
| The record event JSON: one with a volume, one with `null` | Student 5 |
| The list of fields you read in the plan event | Student 4 |
| The request you send to `POST /predict-leaf` | Owner of the Python service |
| JSON of the analytics answer | Front-end owner |
| Your OpenAPI file | Everyone |

**Tell the others BEFORE you change:** any field of the record event, the thresholds, the flag names, or the upload limits.

## 17. Safe extensions

**A. Easy, inside MS6 only**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Weekly summary of planned and recorded | Low | Clear view | Reading it as "saving" | MS6 | Keep the neutral words |
| Fixed choices for the note ("low pressure", "power cut", "rain") | Low | Cleaner notes | None | MS6 | Free text stays possible |
| Export the journal as a CSV file | Low | The farmer keeps his data | None | MS6 | Read-only |

**B. Needs a contract discussion**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Correct or cancel a record | Medium | Fixes typing errors | MS5's copy must follow | MS5 | New event `irrigation.record.corrected`; old event unchanged |
| A "from another source" mark on a record | Low | Correct basin use in MS5 | New event field | MS5 | Optional field, default false |
| Compare with the weather the plan used | Medium | Better context | Needs plan inputs in the event | MS4 | Optional event fields |

**C. Needs team and professor approval**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Keep the leaf photos | Medium | History of the plant | Privacy, storage, larger scope | Python, team | Store outside the database; owner-only access |
| A water meter that sends readings | High | True volumes | Hardware; out of scope | MS5 | New kind "MEASURED" only with a device |
| A statement of cause for flags | High | Sounds helpful | Cannot be proven with our data | — | Do not do it |

## 18. Five-minute defense

**Script (about five minutes, simple English)**

"My service is MS6, Irrigation Journal and Analytics. The problem: a plan is only a plan. The farmer needs to write what he really did and see large differences.

It has its own database, `journal_db`: records, copies of planned days, and results of leaf checks.

A request comes like this. The browser sends a record with a token through the Gateway. I ask MS1 if the user owns the plot. I compute the volume only if the flow is known: minutes times sixty times litres per second, divided by one thousand. I save the record.

One event out: after saving, I publish `irrigation.recorded`. MS5 uses it. One event in: I consume the plan event of MS4 and keep the planned days.

One REST call: for a day with a large difference, I ask MS2 for the weather of that day, as context.

One failure: if the farmer knows only the minutes, the volume is unknown. I send null, not zero.

My tests: 120 minutes at 5 litres per second is 36 cubic metres; a duplicate plan event does not double the rows; a 57 percent difference is flagged with cause unknown.

Why not another design? If I computed the plan myself, MS4 and I could disagree. I only compare."

**Ten questions you may get**

1. What is the difference between a plan and a record?
2. How do you compute a volume from minutes?
3. What if the flow is unknown?
4. Why do you send `null` and not 0?
5. When is a day flagged?
6. Can you say why a day was different?
7. Did the farmer save water when he used less?
8. What happens when the plan event arrives twice?
9. Does the leaf photo change the irrigation plan?
10. What works when the Python service is down?

**Model answers**

1. The plan is MS4's estimate. The record is what the farmer says he did.
2. Minutes × 60 × litres per second ÷ 1,000 = cubic metres.
3. The volume is UNKNOWN. I still save the record.
4. Zero means "no water was used". MS5 would count it. `null` means "we do not know".
5. When the difference is more than 30% of the plan and more than 5 m³. Both are settings.
6. No. I show the note and the weather as context. The cause field is UNKNOWN.
7. I cannot say. Less water may also mean a thirsty crop.
8. The event ID is already saved, so nothing is stored again.
9. No. It is a separate, optional screening. It never touches water numbers.
10. Everything except the leaf check.

## 19. Definition of Done

You are done when you can show each line, with real evidence from your own laptop.

- [ ] The service starts with one command and answers `GET /hello`.
- [ ] It uses only its own database `journal_db`.
- [ ] Every endpoint of chapter 7 exists and is in Swagger UI (screenshot).
- [ ] Good input gives 200 or 201. Bad input gives 400 or 422. No token gives 401. Another user gives 403.
- [ ] The tests of chapter 14 run. You keep the real output.
- [ ] The service is in Eureka, reads Config Server, and works through the Gateway.
- [ ] The service runs in Docker Compose with the others.
- [ ] Your commits are regular and carry your name.
- [ ] The README says how to run and test the service.
- [ ] You did not read or write another service's database.
- [ ] You can say the sentence at the end of this chapter without notes.
- [ ] The two hand examples (36 m³; +57% flagged) pass as automatic tests.
- [ ] A duplicate plan message leaves the row count unchanged (show before and after).
- [ ] An unknown volume travels as `null` in your event (show the message).
- [ ] No answer of your service contains "saved", "saving" or "leak".

**Say it without notes:** "My service solves the question 'what did the farmer really do, and how does it compare with the plan?'. It receives irrigation records from the farmer and plan days from MS4's event. It stores records, plan copies and leaf-check results in its own database. It sends a record event to MS5 and a day-by-day comparison to the farmer. It uses Spring Boot, OpenFeign and RabbitMQ. If MS2 fails, the comparison is shown without weather context; if the Python service fails, only the leaf check is unavailable."

## 20. Sources, assumptions, open decisions, handoff

**Sources**

| Source | Status |
|---|---|
| Official mini-project presentation (13 slides) | VERIFIED, read on 16 November 2026 |
| Official module sheet | VERIFIED, read on 16 November 2026 |
| Team proposal "AquaWise Technical Architecture Proposal v1" | Read in full. PROPOSED, not approved. |
| Professor's messages to the team; team repository | NOT SEEN by the author |
| Vendor pages listed in file 00, section 13 | VERIFIED on the dates given there |

**Extra sources for MS6**

| Source | Status |
|---|---|
| RabbitMQ reliability, https://www.rabbitmq.com/docs/reliability | VERIFIED: confirm only after the work is done; messages can be delivered again |
| Handbook 07 (Python service) | PROPOSED; its model is not chosen yet |

**Assumptions (ASSUMED)**

- Thresholds 30% and 5 m³. Upload: JPEG or PNG, at most 5 MB. Records are not edited.
- The image is not stored.

**Open decisions**

- Team: is the leaf-photo proxy part of MS6 in the MVP, or added last?
- Team: are the thresholds right for the demo data?
- Professor: is the image feature expected, optional, or replaced by another function?

**Handoff to the next student.** Student 5 (MS5) consumes your record event. Agree on `volumeM3: null` together. The Python owner needs your request example before writing the route.

**This handbook is a proposed plan. It is not deployed code. No output in it was produced by running a program.**

## Self-test

Try to answer before you look at the answer key below.

1. 120 minutes at 5 L/s: how many cubic metres?
2. The farmer gives only "90 minutes". What is stored?
3. Planned 38.33, recorded 60. Is the day flagged? With which cause?
4. Who computes the plan?
5. The plan event arrives twice. How many plan rows do you have?
6. May MS6 write "water saved"?

## Answer key

1. 36 m³.
2. `volumeM3 = null`, `volumeKind = UNKNOWN`. Never 0.
3. Yes: `MORE_THAN_PLAN`. The cause is UNKNOWN.
4. MS4. MS6 only keeps a copy.
5. The same number as after the first one. The duplicate is ignored.
6. No. A lower record is not a proven saving.
