# MS3 — Crop Suitability and Seasons — Student Handbook

## 1. Cover

| | |
|---|---|
| Service | MS3 "Crop Suitability & Seasons" |
| Owner | Student 3 (name: to assign) |
| Technology | Java and Spring Boot (use the versions of the course workshops) |
| Own database | `crop_db` (PROPOSED: MySQL. The official deck lists H2 and MySQL.) |
| Status | **PROPOSAL. NOT YET APPROVED by the professor. NOT implemented.** |
| Source | Team proposal v1; official mini-project presentation and module sheet |
| Last check of sources | 16 November 2026 |
| Read together with | `00_AquaWise_Shared_Integration_Rules.md` |

> **Today I can do:** Open the FAO-56 chapter 6 page. Find tomato in Table 11 (stage lengths) and Table 12 (Kc). Copy the numbers into the table of chapter 6 and check them against this handbook.

> **No one should modify this contract without notifying:** Student 4 (MS4 reads your Kc series), Students 1 and 2 (you call them), and the front-end owner.

Status words (VERIFIED, PROPOSED, ASSUMED, TEACHING EXAMPLE and others) are explained at the top of file 00.

## 2. Simple explanation

**The farmer's problem.** Before planting, Ahmed asks: "Can tomato grow here, planted in April?" After planting, the other services ask: "How far is the crop today?" A young plant uses less water than a full plant.

**What we build.** MS3 does three things:

1. It keeps a **small list of crops** with numbers copied from named sources.
2. It runs **three simple checks** for a crop on a plot and explains each result.
3. It records the **planting** Ahmed chooses, and gives the crop's **Kc for each day**.

**What is Kc?** A number, usually between 0.3 and 1.2. It says how much water this crop uses compared with a reference grass field. Small plant, small Kc. Full plant, large Kc. Kc comes from FAO tables.

**Why this service exists.** Crop knowledge is one job. MS4 needs Kc but should not keep crop tables. One place, one source.

**What the farmer sees.** Two crop cards. Each has three lines: PASS, WARNING or UNKNOWN, with the reason and the source. No "best crop". No score. Ahmed decides.

## 3. Story of Ahmed

All values here are a TEACHING EXAMPLE, except the FAO and ECOCROP numbers, which are copied from the sources named in chapter 20.

1. **Input.** Ahmed picks Plot A and the planting date 20 April 2027. He asks for crop options.
2. **Action.** MS3 asks MS1: "May Ahmed use Plot A? Where is it?" Yes: 35.68, 10.10.
3. **Action.** MS3 asks MS2 for the soil and climate of Plot A. MS2 answers: pH 8.1 (DECLARED), typical mean temperatures April 17, May 21, June 26, July 29, August 29, September 26 °C.
4. **Result for tomato.**
   - Planting window: April is inside the source's months (April, May). **PASS.**
   - Season temperature: the source's best range is 20 to 27 °C. April is below it; July and August are above it. All months are inside the wider range 7 to 35 °C. **WARNING**, with the months named.
   - Soil pH: 8.1 is above the source's range (5.0 to 7.5). **WARNING**: "global table; not a local judgment".
5. **Result for bell pepper.** Window PASS. Temperature and pH: **UNKNOWN**, "no source values loaded yet for this crop".
6. **Action.** Ahmed chooses tomato. MS3 saves a planting: Plot A, tomato, 20 April 2027, status ACTIVE.
7. **Later.** MS4 asks: "Kc of this planting from 5 to 11 July?" 5 July is day 77 of the season. That is the middle stage. MS3 answers 1.15 for each of the seven days.

Tiny prediction question: what is the Kc on day 50? The first stage is 30 days at 0.60. The second stage is 40 days and climbs to 1.15. (Answer in chapter 10.)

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

- Crop profiles for a few crops, each number with its source.
- Three checks: planting window, season temperature, soil pH.
- Plantings and their status.
- The Kc of each day of a planting.

**Out of scope**

- Any volume in cubic metres and any ETc. MS3 gives Kc. MS4 multiplies.
- Weather and soil storage (MS2).
- Choosing for the farmer. No ranking, no yield, no price, no "best".

**What NOT to do. Each line would damage a teammate's work.**

| Do not | Why it hurts |
|---|---|
| Compute `Kc × ET0` or a volume | Two services would give two water numbers. Only MS4 (Student 4) computes. |
| Invent a crop number without a source | Student 3 cannot defend it, and MS4's result becomes wrong. |
| Return "FAIL" or "not suitable" from a global table | Tomato is grown in Tunisia on soils the table would reject. A false ban is worse than a warning. |
| Assume a pH when MS2 gave `null` | The check must be UNKNOWN. |
| Store soil or weather in `crop_db` | They belong to MS2 (Student 2). |
| Change the Kc answer shape alone | MS4's client breaks. |

## 6. Data model and ownership

MS3 owns three tables. Types are PROPOSED.

**Table `crop_profile`** (reference data, loaded by a seed script; same for all users)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `code` | text | yes | `TOMATO`, `BELL_PEPPER` |
| `name` | text | yes | Display name |
| `plantingMonths` | list of 1–12 | yes | Months of the source row |
| `stageIniDays`, `stageDevDays`, `stageMidDays`, `stageLateDays` | number | yes | Length of the four stages |
| `kcIni`, `kcMid`, `kcEnd` | decimal | yes | Kc at start, middle, end |
| `tempOptMinC`, `tempOptMaxC`, `tempAbsMinC`, `tempAbsMaxC` | decimal | no | Temperature ranges. `null` if no source was read |
| `phAbsMin`, `phAbsMax` | decimal | no | Soil pH range. `null` if no source was read |
| `sourceKc`, `sourceStages`, `sourceEcology` | text | yes | Where each group of numbers comes from |
| `localNote` | text | no | What is not checked for Tunisia |
| `version` | number | yes | Goes up when a number changes |

**Seed values (PROPOSED; the team must re-check them on the source pages)**

| Crop | Planting months | Stages (days) | Kc start / middle / end | Temperature best / wide (°C) | Soil pH range |
|---|---|---|---|---|---|
| Tomato | April, May | 30, 40, 45, 30 = 145 | 0.60 / 1.15 / 0.80 | 20–27 / 7–35 | 5.0–7.5 |
| Bell pepper | April to June | 30, 35, 40, 20 = 125 | 0.60 / 1.05 / 0.90 | not loaded | not loaded |

Notes: FAO gives 0.70 to 0.90 for the tomato end value; 0.80 is a team choice (ASSUMED). FAO gives 25 or 30 days for the first pepper stage; 30 is a team choice (ASSUMED). The author did not open the pepper ecology sheet, so those cells stay empty.

**Table `crop_assessment`** (private)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID |
| `plotId`, `ownerSub` | UUID, text | yes | The plot (ID only) and the owner from the token |
| `cropCode`, `plantingDate` | text, local date | yes | What was assessed |
| `checks` | list | yes | For each check: name, result, reason, source |
| `profileVersion` | number | yes | Which version of the profile was used |
| `createdAt` | UTC time | yes | When |

**Table `planting`** (private)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID. MS4 and MS5 use it |
| `plotId`, `farmId`, `ownerSub` | UUID, UUID, text | yes | From MS1's access answer and the token |
| `cropCode`, `plantingDate` | text, local date | yes | The farmer's choice |
| `status` | ACTIVE, HARVESTED, ABANDONED | yes | Only forward: ACTIVE to one of the two others |
| `profileVersion` | number | yes | Version used for Kc |

**Unknown data.** A missing range in a profile is `null`. The check that needs it answers UNKNOWN.

## 7. API contract

All endpoints are PROPOSED. They do not exist in a repository yet. All need a JWT.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `GET /api/v1/crops` | List the supported crops with their sources | Front end | 200 | 401 |
| `POST /api/v1/crop-assessments` | Run the three checks for one or more crops on a plot | Front end | 201 | 400, 401, 403, 404, 503 |
| `POST /api/v1/plantings` | Confirm a crop and a planting date for a plot | Front end | 201 | 400, 401, 403, 404, 409, 503 |
| `GET /api/v1/plantings?plotId=` | My plantings on a plot | Front end | 200 | 401, 403 |
| `GET /internal/plantings/{id}/kc?from=&to=` | Kc for each day between two dates | MS4 | 200 | 401, 403, 404, 422 |

`GET /api/v1/crops` and `GET /api/v1/plantings` are small additions to v1 (file 00, section 7).

**Exchange 1: assessment** (ILLUSTRATIVE / NOT EXECUTED)

```
POST /api/v1/crop-assessments
Authorization: Bearer <Ahmed's token>

{ "plotId": "c41d0000-0000-4000-8000-000000000007",
  "plantingDate": "2027-04-20", "cropCodes": ["TOMATO"] }
```

```
201 Created

{ "plotId": "c41d0000-0000-4000-8000-000000000007", "plantingDate": "2027-04-20",
  "results": [ {
    "cropCode": "TOMATO", "profileVersion": 1,
    "checks": [
      { "name": "PLANTING_WINDOW", "result": "PASS",
        "reason": "April is inside the source months (April, May).",
        "source": "FAO-56 Table 11, tomato, Mediterranean row" },
      { "name": "SEASON_TEMPERATURE", "result": "WARNING",
        "reason": "April is below and July, August are above the best range 20-27 C. All months are inside 7-35 C.",
        "source": "ECOCROP tomato sheet; typical months from MS2 (SCENARIO)" },
      { "name": "SOIL_PH", "result": "WARNING",
        "reason": "Declared pH 8.1 is above the table range 5.0-7.5. Global table; not a local judgment.",
        "source": "ECOCROP tomato sheet; pH DECLARED by the farmer" }
    ] } ],
  "note": "These checks are a first screen. They are not advice from an agronomist." }
```

**Exchange 2: Kc for MS4** (ILLUSTRATIVE / NOT EXECUTED)

```
GET /internal/plantings/7b0c0000-0000-4000-8000-000000000012/kc?from=2027-07-05&to=2027-07-11
Authorization: Bearer <Ahmed's token, forwarded by MS4>
```

```
200 OK

{ "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "cropCode": "TOMATO", "profileVersion": 1,
  "source": "FAO-56 Tables 11 and 12",
  "days": [
    { "date": "2027-07-05", "dayIndex": 77, "stage": "MID", "kc": 1.15 },
    { "date": "2027-07-06", "dayIndex": 78, "stage": "MID", "kc": 1.15 }
  ] }
```

(The real answer has one line per day.) A date after the last day of the season gives 422 with code `DATE_OUTSIDE_SEASON`. A second user's token gives 403.

## 8. Request flow

```mermaid
sequenceDiagram
    participant B as Browser
    participant G as Gateway
    participant M3 as MS3
    participant M1 as MS1
    participant M2 as MS2
    participant D as crop_db
    participant M4 as MS4
    B->>G: POST /api/v1/crop-assessments + token
    G->>M3: same request + token
    M3->>M1: GET /internal/plots/{id}/access + token
    M1-->>M3: allowed, farmId, place
    M3->>M2: GET /api/v1/environment/plots/{id} + token
    M2-->>M3: soil, typical months (or no answer)
    M3->>D: read crop profiles, save assessment
    M3-->>B: checks with reasons and sources
    M4->>M3: GET /internal/plantings/{id}/kc + token
    M3->>D: read planting and profile
    M3-->>M4: Kc for each day
```

Every arrow:

| Sender → receiver | What is sent | Why | If it fails |
|---|---|---|---|
| Browser → Gateway → MS3 | Request and token | Only door | 503 if MS3 is down |
| MS3 → MS1 | Plot ID and the user's token | Owner and place | MS3 answers 503. No assessment, no planting |
| MS3 → MS2 | Plot ID and the user's token | Soil and typical temperatures | Temperature and pH checks say UNKNOWN. The window check still works |
| MS4 → MS3 | Planting ID, dates, the user's token | MS4 needs Kc for its formula | MS4 answers 503 and saves no plan |

MS3 checks the token on every request. For the Kc call it compares the token's `sub` with `planting.ownerSub`. It needs no call to MS1 for that.

**MS3 never calls MS4.** If it did, the two services would call each other in a circle.

Timeouts (ASSUMED): 3 seconds to connect, 5 seconds to read.

## 9. Events (asynchronous messages)

**MS3 does not publish and does not consume any event in the MVP.**

Why: MS4 needs Kc **before** it can compute. It must wait for the answer. That is REST.

One weak point to know: when a planting becomes HARVESTED, MS4 and MS5 are not told. Old plans simply end. A "planting closed" event could fix this later (chapter 17).

## 10. Business logic

MS3 owns two pieces of logic. It owns **no** water formula.

**Logic 1: Kc of a day** (formula from FAO-56, chapter 6)

- Day 1 is the planting date.
- First stage: Kc = `kcIni`. Middle stage: Kc = `kcMid`.
- In the second and the last stage, Kc moves in a straight line:

`Kc(day) = Kc before + (day − days of all earlier stages) ÷ days of this stage × (Kc after − Kc before)`

**Worked example: tomato, day 50.** Earlier stage: 30 days. This stage: 40 days, from 0.60 to 1.15.

`Kc = 0.60 + (50 − 30) ÷ 40 × (1.15 − 0.60) = 0.60 + 0.5 × 0.55 = 0.875`

This answers the prediction question of chapter 3.

More points to test: day 10 → 0.60. Day 77 → 1.15. Day 130 → 1.15 + (130 − 115) ÷ 30 × (0.80 − 1.15) = 0.975.

**Logic 2: the three checks**

| Check | PASS | WARNING | UNKNOWN |
|---|---|---|---|
| Planting window | The month of the date is in `plantingMonths` | It is not | Never (the profile always has months) |
| Season temperature | Every season month's typical temperature is inside the best range | At least one month is outside the best range. The reason names the months, and says if a month is outside the wide range | MS2 gave no answer, or the profile has no range |
| Soil pH | The declared pH is inside the range | It is outside. The reason says "global table; not a local judgment" | No pH declared, or the profile has no range |

There is no FAIL and no total score.

**What the result does NOT prove.** A PASS does not promise a harvest. A WARNING does not forbid the crop. The tables are global and old. The pH is what the farmer typed. The temperatures are a grid of several kilometres.

**Edge cases**

1. MS2 is down: two checks are UNKNOWN, with the reason "environment data not available now". The assessment is still returned with status 201.
2. A plot already has an ACTIVE planting: a second one is refused with 409. The farmer must close the first.

## 11. Proposed project layout

All paths are PROPOSED. They are not paths of an existing repository.

```
ms3-crop-suitability/
  pom.xml                      # list of libraries (use the workshop versions)
  Dockerfile                   # how to build the box for this service
  src/main/java/tn/esprit/aquawise/crop/
    controller/                # receives HTTP requests, returns status codes
    dto/                       # JSON shapes that go in and out, with validation
    service/                   # the business rules; no HTTP here
    repository/                # reads and writes ONLY crop_db
    entity/                    # Java classes saved as table rows
    client/                    # small interfaces to call other services
    messaging/                 # event publisher or consumer (only if chapter 9 says so)
    config/                    # security, clients, settings
  src/main/resources/
    application.yml            # name of the service, link to Config Server
  src/test/java/tn/esprit/aquawise/crop/   # tests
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

For MS3, add one more paper: the seed table of chapter 6 with the exact source row of every number. The professor may ask "where does 1.15 come from?".

## 13. Implementation steps AFTER approval

Start this chapter only after the design is approved. Each step is small. Write down the **real** output you see. Never copy an "expected" output into a report as if it happened.

| # | You start with | Small action | Evidence you should see | If it fails |
|---|---|---|---|---|
| 1 | A laptop | Install the tools of the workshops: Java, Git, Docker, an editor. | `java -version` prints a version. | Use the version of the workshops. Ask the team. |
| 2 | The workshop versions of Spring Boot and Spring Cloud | Create an empty Spring Boot project named `ms3-crop-suitability`. Add: web, validation, JPA, database driver, Eureka client, Config client, security resource server, Swagger. | The project starts and prints "Started". | Read the first error line. Most often two versions do not match. |
| 3 | The empty project | Add `GET /hello` that returns a short text. | The browser shows the text. | Check the port and the controller annotation. |
| 4 | A running database | Connect to your own database `crop_db`. | The service starts without a database error. | Check the address, the user and the password. |
| 5 | Chapter 6 | Write the first entity and its repository. | A test saves one row and reads it back. | Compare field names with chapter 6. |
| 6 | Chapter 7 | Write the first endpoint with a DTO and validation. | 201 for good JSON, 400 for bad JSON. | Check the validation annotations on the DTO. |
| 7 | A JWT from Keycloak | Protect the endpoints. Read `ownerSub` from the token. | No token gives 401. Another user gives 403. | Check the issuer address (file 00, section 5.4, and the JWT guide). |
| 8 | Eureka and Config Server running | Register the service. Read settings from Config Server. | The service appears on the Eureka page. | Check the service name and the Config Server address. |
| 9 | The Gateway | Add your routes from file 00, section 6. | The same request works through the Gateway. | Check the path pattern. Do not add `/internal/`. |
| 10 | The seed table of chapter 6 | Write the seed script for the two crop profiles. | `GET /api/v1/crops` lists two crops with their sources. | Compare each number with the source page again. |
| 11 | Example answers of MS1 and MS2 | Add the two clients. Forward the token. Treat "MS2 did not answer" as UNKNOWN, not as an error. | With MS2 stopped: 201 with two UNKNOWN checks. With MS1 stopped: 503. | Check your timeout and your fallback code. |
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

"Unit" = one rule tested alone. "Integration" = your service with its database, a token and fake MS1 and MS2. "Demo" = shown live.

| # | Kind | Scenario | Expected |
|---|---|---|---|
| 1 | Unit | Tomato, day 10, 50, 77, 130 | Kc 0.60, 0.875, 1.15, 0.975 |
| 2 | Unit | Tomato, day 146 | 422 `DATE_OUTSIDE_SEASON` |
| 3 | Unit | Tomato planted in November | Window check WARNING |
| 4 | Unit | No pH from MS2 | pH check UNKNOWN; no assumed value |
| 5 | Unit | pH 8.1 | pH check WARNING with the words "global table" |
| 6 | Integration | MS2 does not answer | 201; temperature and pH checks UNKNOWN |
| 7 | Integration | MS1 does not answer | 503; nothing saved |
| 8 | Integration | Second user asks Kc of Ahmed's planting | 403 |
| 9 | Integration | Second ACTIVE planting on the same plot | 409 |
| 10 | Unit | Bell pepper (no ecology values loaded) | Temperature and pH checks UNKNOWN |
| 11 | Unit | Search every answer for the words "FAIL", "best", "score" | None found |
| 12 | Demo | Change the planting date from April to November | The window line changes from PASS to WARNING |

## 15. Failure and security scenarios

| What breaks | What the user sees | What MS3 does | No data leak because |
|---|---|---|---|
| MS2 is down | Two lines say "UNKNOWN: environment data not available now" | Still returns the window check | Nothing private is shown |
| MS1 is down | "Cannot check the owner now" (503) | Saves nothing | No check, no action |
| Wrong owner | 403 | Refuses | The answer has no assessment or planting |
| A profile has no range | "UNKNOWN: no source values for this crop" | Never guesses | — |
| Date outside the season | 422 | Returns no Kc | — |
| `crop_db` is down | 503 | Saves nothing | — |

## 16. Your work, and what you hand to teammates

**You give to teammates**

| Artifact | For whom |
|---|---|
| JSON of the Kc answer (good, 403, 422) | Student 4 |
| The four test points of Kc (days 10, 50, 77, 130) | Student 4, for the joint test |
| The seed table with sources | The team and the professor |
| JSON of an assessment (with PASS, WARNING, UNKNOWN) | Front-end owner |
| Your OpenAPI file | Everyone |

**Tell the others BEFORE you change:** a Kc value, a stage length, the day-count rule, the Kc answer shape, or the names PASS, WARNING, UNKNOWN.

## 17. Safe extensions

**A. Easy, inside MS3 only**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Show the four stage dates of a planting | Low | A clear calendar | None | MS3 | New read-only endpoint |
| Load the pepper temperature and pH ranges after reading the source | Low | Fewer UNKNOWN | A wrong copy | MS3 | Raise `version`; keep the source line |
| A third crop with a full source row | Medium | Richer demo | More data to defend | MS3 | Only with all source fields filled |

**B. Needs a contract discussion**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Kc for a crop that is not planted yet (a "what if") | Medium | Compare water of two crops | MS4 and MS5 need a new input | MS4, MS5 | New endpoint; the old one stays |
| "Planting closed" event | Medium | Plans stop for harvested crops | New event to maintain | MS4, MS5, MS6 | New routing key |
| Soil texture check | Low | One more reason line | Farmers may not know texture | MS2 | New check name; old checks unchanged |

**C. Needs team and professor approval**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Local Kc and dates from a Tunisian source | Medium | More believable | The source must be found and cited | MS4 | New profile version; old tests updated together |
| A ranking of crops | Medium | Looks like "recommendation" | False trust; hard to defend | Front end | Do not do it without a real method |
| A trained recommendation model | High | — | Forbidden: no model training in this project | — | Not allowed |

## 18. Five-minute defense

**Script (about five minutes, simple English)**

"My service is MS3, Crop Suitability and Seasons. The problem: the farmer wants to know if a crop fits his plot, and the water service needs to know how grown the crop is today.

It has its own database, `crop_db`: crop profiles, assessments and plantings.

A request comes like this. The browser sends it with a token through the Gateway. I ask MS1 for the owner and the place. I ask MS2 for soil and typical temperatures. I run three checks and answer PASS, WARNING or UNKNOWN, each with a reason and a source.

One REST call: MS4 calls my `GET /internal/plantings/{id}/kc`. I give the Kc of each day from the FAO stage table.

One failure: if MS2 is down, two checks say UNKNOWN. I do not guess.

My tests: Kc on days 10, 50, 77 and 130; missing pH; wrong owner; a date after the season.

Why not another design? If I also computed water volumes, MS4 and I could disagree. I give Kc; MS4 multiplies."

**Ten questions you may get**

1. What is Kc?
2. Where do your Kc numbers come from?
3. Are they right for Kairouan?
4. Why is there no FAIL?
5. What happens with no soil pH?
6. Why do you not compute the water volume?
7. How do you compute Kc on day 50?
8. Why can MS3 not call MS4?
9. Is this a recommendation system?
10. Why only two crops?

**Model answers**

1. A number that compares the crop's water use with a reference grass field. It grows with the plant.
2. FAO-56, Table 12 for Kc and Table 11 for stage lengths. Each number has its row in my seed table.
3. They are general values. FAO says local values are better. We say this on the screen.
4. Our tables are global. Tomato grows in Tunisia on soils the table would reject. A warning is honest; a ban would be false.
5. The check says UNKNOWN. I never assume a value.
6. Only MS4 owns the water formula. One formula in one place.
7. Straight line between 0.60 and 1.15 over 40 days: day 50 is halfway, so 0.875.
8. MS4 already calls me. A call back would make a circle.
9. No. It is a first screen with three sourced checks. The farmer chooses.
10. Each crop needs sourced numbers we can defend. Two complete crops are better than ten weak ones.

## 19. Definition of Done

You are done when you can show each line, with real evidence from your own laptop.

- [ ] The service starts with one command and answers `GET /hello`.
- [ ] It uses only its own database `crop_db`.
- [ ] Every endpoint of chapter 7 exists and is in Swagger UI (screenshot).
- [ ] Good input gives 200 or 201. Bad input gives 400 or 422. No token gives 401. Another user gives 403.
- [ ] The tests of chapter 14 run. You keep the real output.
- [ ] The service is in Eureka, reads Config Server, and works through the Gateway.
- [ ] The service runs in Docker Compose with the others.
- [ ] Your commits are regular and carry your name.
- [ ] The README says how to run and test the service.
- [ ] You did not read or write another service's database.
- [ ] You can say the sentence at the end of this chapter without notes.
- [ ] The four Kc test points give 0.60, 0.875, 1.15 and 0.975.
- [ ] Every number of a crop profile has a source line.
- [ ] No answer of your service contains FAIL, "best" or a score.

**Say it without notes:** "My service solves the question 'which of our few crops fits this plot, and where is the crop in its season today?'. It receives the plot from MS1 and soil and climate from MS2. It stores crop profiles with sources, assessments and plantings. It sends check results to the farmer and the daily Kc to MS4. It uses Spring Boot with its own database. If MS2 fails, the checks that need it say UNKNOWN; if MS1 fails, MS3 refuses, because it cannot know the owner."

## 20. Sources, assumptions, open decisions, handoff

**Sources**

| Source | Status |
|---|---|
| Official mini-project presentation (13 slides) | VERIFIED, read on 16 November 2026 |
| Official module sheet | VERIFIED, read on 16 November 2026 |
| Team proposal "AquaWise Technical Architecture Proposal v1" | Read in full. PROPOSED, not approved. |
| Professor's messages to the team; team repository | NOT SEEN by the author |
| Vendor pages listed in file 00, section 13 | VERIFIED on the dates given there |

**Extra sources for MS3**

| Source | Status |
|---|---|
| FAO-56 chapter 6 (Tables 11 and 12, Kc formula), https://www.fao.org/4/x0490e/x0490e0b.htm | VERIFIED on 14 November 2026: tomato and bell pepper rows; formula with FAO's own example |
| ECOCROP tomato sheet, https://ecocrop.apps.fao.org/ecocrop/srv/en/dataSheet?id=1379 | Seen as a search excerpt on 14 November 2026: temperature 20–27 best, 7–35 wide; pH 5.5–6.8 best, 5–7.5 wide. Re-open it before the defense |
| ECOCROP sheet for bell pepper | NOT OPENED. Those values are not loaded |
| FAO note on ECOCROP, https://www.fao.org/land-water/resources/tools/databases/ecocrop/en | VERIFIED on 14 November 2026: built in 1999, no longer maintained since about 2015 |

**Assumptions (ASSUMED)**

- Tomato end Kc 0.80. Pepper first stage 30 days.
- The temperature check uses the typical mean temperature of each season month.
- One ACTIVE planting per plot.
- Tomato and bell pepper as the two crops. Nobody checked this pair with a Tunisian agronomist.

**Open decisions**

- Team: accept `GET /api/v1/crops` and `GET /api/v1/plantings` (file 00, section 7)?
- Team: who reads the pepper ecology sheet and fills the profile?
- Professor: is a screen with three checks accepted as "crop recommendation"?

**Handoff to the next student.** Student 4 (MS4) needs your Kc answer and the four test points. Give them before Student 4 writes the client.

**This handbook is a proposed plan. It is not deployed code. No output in it was produced by running a program.**

## Self-test

Try to answer before you look at the answer key below.

1. What does MS3 give to MS4?
2. Tomato, day 50: what is Kc?
3. MS2 is down. What do the temperature and pH checks say?
4. Why is there no FAIL result?
5. Which two services does MS3 call?
6. May MS3 compute cubic metres of water?

## Answer key

1. The Kc of each day of a planting, with the stage and the source.
2. 0.875.
3. UNKNOWN, with a reason. The window check still works.
4. The tables are global. A ban from a global table could be false for Tunisia.
5. MS1 and MS2.
6. No. Only MS4 computes water.
