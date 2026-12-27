# MS1 — Farm and Plot — Student Handbook

## 1. Cover

| | |
|---|---|
| Service | MS1 "Farm & Plot" |
| Owner | Student 1 (name: to assign) |
| Technology | Java and Spring Boot (use the versions of the course workshops) |
| Own database | `farm_db` (PROPOSED: MySQL. The official deck lists H2 and MySQL.) |
| Status | **PROPOSAL. NOT YET APPROVED by the professor. NOT implemented.** |
| Source | Team proposal v1; official mini-project presentation and module sheet |
| Last check of sources | 16 November 2026 |
| Read together with | `00_AquaWise_Shared_Integration_Rules.md` |

> **Today I can do:** Draw one farm with two plots on paper. Under each, write the fields from chapter 6. Circle the required ones.

> **No one should modify this contract without notifying:** Students 2, 3, 4, 5 and 6. All five services call MS1.

Status words (VERIFIED, PROPOSED, ASSUMED, TEACHING EXAMPLE and others) are explained at the top of file 00.

## 2. Simple explanation

**The farmer's problem.** Ahmed has a farm near Kairouan with several plots. Every other part of AquaWise needs to know three things first: which plot, how big, and whose plot.

**What we build.** MS1 is the register of farms and plots. It keeps the owner of each farm.

**Why this service exists.** If each service kept its own list of plots, the lists would disagree. With MS1, there is one list. Everyone asks MS1.

**What the farmer sees.** Ahmed creates his farm and two plots. He sees only his own farms. Another user cannot see them.

**Two words you must not mix.**

| Word | Question | Who answers |
|---|---|---|
| Authentication | "Who are you?" | Keycloak. It checks the password and gives a token (JWT). |
| Authorization | "Is this farm yours?" | MS1. It compares the user ID in the token with the owner of the farm. |

MS1 never sees a password. MS1 never creates a token.

## 3. Story of Ahmed

All values here are a TEACHING EXAMPLE.

1. **Input.** Ahmed logs in on the web page. Keycloak gives his browser a token. Inside the token, his ID (`sub`) is `ahmed-123`.
2. **Action.** Ahmed types: farm name "Ferme Ahmed", latitude 35.68, longitude 10.10.
3. **Result.** MS1 saves the farm with `ownerSub = ahmed-123`. Ahmed did not type his ID. MS1 took it from the token.
4. **Action.** Ahmed adds "Plot A", 5,000 m², drip irrigation, efficiency 0.90. He gives no location for the plot.
5. **Result.** MS1 saves Plot A. When someone asks where Plot A is, MS1 answers with the farm location and says `"locationSource": "FARM"`.
6. **Action.** Ahmed adds "Plot B", 3,000 m². He does not know the efficiency.
7. **Result.** MS1 saves Plot B with `efficiencyFraction = null` and `efficiencyKind = UNKNOWN`. It does not write 0.
8. **Later.** MS4 wants to compute water for Plot A. It asks MS1 for the plot with Ahmed's token. MS1 answers. A user named Salma asks for the same plot with her token. MS1 answers 403.

Tiny prediction question: Salma sends a request with `"ownerSub": "ahmed-123"` in the JSON body. Does MS1 believe her? (Answer in chapter 10.)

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

- Create and read farms. Create and read plots. Set the irrigation setup of a plot.
- Keep the owner ID of each farm.
- Answer two internal questions for other services: "may this user use this plot?" and "may this user use this farm?"

**Out of scope**

- Passwords, login pages, tokens (Keycloak does this).
- Weather, soil, crops, water numbers, deliveries, irrigation records.
- Workers, managers, invitations, shared farms. These come LATER, not in the MVP.

**What NOT to do. Each line would damage a teammate's work.**

| Do not | Why it hurts |
|---|---|
| Add a `soilPh` column to the plot | Soil belongs to MS2 (Student 2). Two places would disagree. |
| Add a `cropName` column to the plot | Plantings belong to MS3 (Student 3). |
| Compute a water volume from the area | Only MS4 (Student 4) computes water. |
| Rename `areaM2` to `area` | MS4 reads `areaM2`. Its code would break. |
| Delete a plot row | MS3, MS4, MS5 and MS6 keep the plot ID. Their data would point to nothing. Use `archived = true`. |
| Let other services read `farm_db` directly | One database per service is a course rule (VERIFIED). |

## 6. Data model and ownership

MS1 owns two tables. Types are PROPOSED.

**Table `farm`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID of the farm. MS1 creates it. |
| `ownerSub` | text | yes | User ID from the token. Never from the body. |
| `name` | text | yes | Name chosen by the farmer. |
| `latitude`, `longitude` | decimal | yes | Place of the farm, in degrees. Label: DECLARED. |
| `areaM2` | decimal | no | Total area of the farm. `null` if unknown. |
| `createdAt` | UTC time | yes | When the row was created. |

**Table `plot`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID of the plot. |
| `farmId` | UUID | yes | The farm of this plot. One farm has many plots. |
| `name` | text | yes | For example "Plot A". |
| `areaM2` | decimal | yes | Must be greater than 0. Label: DECLARED. |
| `latitude`, `longitude` | decimal | no | If empty, the farm location is used. |
| `irrigationMethod` | DRIP, SPRINKLER, SURFACE, OTHER | no | Declared by the farmer. |
| `efficiencyFraction` | decimal | no | From 0 to 1, not 0. `null` if unknown. |
| `efficiencyKind` | DECLARED or UNKNOWN | yes | UNKNOWN when the fraction is `null`. |
| `flowLps` | decimal | no | Flow of the plot's system, litres per second. `null` if unknown. |
| `archived` | true/false | yes | Used instead of deleting. |

**Relationship.** `farm 1 — many plot`. A plot has no owner column. Its owner is the owner of its farm.

**Unknown data.** Unknown is `null`, never 0. An efficiency of 0 would make MS4 divide by zero.

**Security.** Every read and every write first compares the token's `sub` with `farm.ownerSub`.

## 7. API contract

All endpoints are PROPOSED. They do not exist in a repository yet. Public endpoints need a JWT.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `POST /api/v1/farms` | Create a farm for the logged-in user | Front end | 201 | 400, 401 |
| `GET /api/v1/farms` | List my farms | Front end | 200 | 401 |
| `POST /api/v1/farms/{farmId}/plots` | Add a plot to my farm | Front end | 201 | 400, 401, 403, 404 |
| `GET /api/v1/plots/{plotId}` | Plot area, location, irrigation setup | Front end, MS3, MS4 | 200 | 401, 403, 404 |
| `PUT /api/v1/plots/{plotId}/irrigation-setup` | Set method, efficiency, flow | Front end | 200 | 400, 401, 403, 404 |
| `GET /internal/plots/{plotId}/access` | "May this user use this plot?" plus location | MS2, MS3, MS6 | 200 | 401, 403, 404 |
| `GET /internal/farms/{farmId}/access` | "May this user use this farm?" | MS5 | 200 | 401, 403, 404 |

Notes:

- `PUT .../irrigation-setup` and `GET /internal/farms/{farmId}/access` are small additions to v1 (file 00, section 7).
- The two `/internal/` paths have no Gateway route. They still need the user's token. The calling service forwards it.

**Exchange 1: create a plot** (ILLUSTRATIVE / NOT EXECUTED)

```
POST /api/v1/farms/9e2b0000-0000-4000-8000-000000000003/plots
Authorization: Bearer <Ahmed's token>

{ "name": "Plot A", "areaM2": 5000,
  "irrigationMethod": "DRIP", "efficiencyFraction": 0.90 }
```

```
201 Created

{ "id": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "name": "Plot A", "areaM2": 5000,
  "latitude": 35.68, "longitude": 10.10, "locationSource": "FARM",
  "irrigationMethod": "DRIP",
  "efficiencyFraction": 0.90, "efficiencyKind": "DECLARED",
  "flowLps": null, "archived": false }
```

What happened: MS1 read `sub` from the token, found the farm, saw the same owner, saved the plot. The body has no owner field.

**Exchange 2: another user asks for access** (ILLUSTRATIVE / NOT EXECUTED)

```
GET /internal/plots/c41d0000-0000-4000-8000-000000000007/access
Authorization: Bearer <Salma's token, forwarded by MS2>
```

```
403 Forbidden

{ "code": "PLOT_NOT_OWNED", "message": "This plot belongs to another user.", "missing": [] }
```

With Ahmed's token the answer is:

```
200 OK

{ "plotId": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "ownerSub": "ahmed-123", "allowed": true,
  "latitude": 35.68, "longitude": 10.10, "locationSource": "FARM" }
```

## 8. Request flow

```mermaid
sequenceDiagram
    participant B as Browser
    participant K as Keycloak
    participant G as Gateway
    participant M1 as MS1
    participant D as farm_db
    participant M2 as MS2
    B->>K: login
    K-->>B: token (JWT) with sub
    B->>G: POST /api/v1/farms/{farmId}/plots + token
    G->>M1: same request + token
    M1->>M1: check token signature, read sub
    M1->>D: read farm, compare ownerSub
    M1->>D: save plot
    M1-->>B: 201 plot
    M2->>M1: GET /internal/plots/{id}/access + user's token
    M1-->>M2: 200 allowed, or 403
```

Every arrow:

| Sender → receiver | What is sent | Why | If it fails |
|---|---|---|---|
| Browser → Keycloak | Login | To get a token | No token, so every later call gives 401 |
| Browser → Gateway → MS1 | Request and token | The Gateway is the only door | 503 from the Gateway if MS1 is down |
| MS1 → `farm_db` | Read and save rows | MS1's own data | 503; nothing is half-saved |
| MS2, MS3, MS4, MS5, MS6 → MS1 | A question with the user's token | They must know the owner and the plot facts | They refuse their own action (see file 00, section 3) |

MS1 makes **no** call to another service. So MS1 has no timeout to set for callers of its own. But five services wait for MS1. MS1 must answer fast.

## 9. Events (asynchronous messages)

**MS1 does not publish and does not consume any event in the MVP.**

Why: other services need the owner answer **now**, before they act. An event arrives "later". "Later" is too late for a security check. So MS1 uses only REST.

A possible event later (not MVP): "plot archived". It needs a team decision (chapter 17).

## 10. Business logic

**Rule 1: the owner comes from the token.** When a farm is created, `ownerSub = sub of the token`. If the body contains an owner field, MS1 ignores it. So Salma cannot create or read data as Ahmed. This answers the prediction question of chapter 3: no, MS1 does not believe her.

**Rule 2: every access is checked.** For a plot: find the plot, find its farm, compare `farm.ownerSub` with the token's `sub`. Different → 403. Plot not found → 404.

**Rule 3: location fallback.** If the plot has no latitude and longitude, answer with the farm's. Add `"locationSource": "FARM"`. Otherwise `"PLOT"`.

**Rule 4: valid numbers.** `areaM2 > 0`. `0 < efficiencyFraction ≤ 1`. `flowLps > 0`. Latitude from −90 to 90, longitude from −180 to 180.

**Rule 5: plot areas and farm area.** Only if the farm has an `areaM2`: the sum of plot areas must not be bigger. ASSUMED: the farm area means the whole land.

**Worked example (TEACHING EXAMPLE).** Farm area 10,000 m². Plot A 5,000. Plot B 3,000. Ahmed adds Plot C 4,000. Sum = 12,000 > 10,000. MS1 answers 409 with code `PLOT_AREA_EXCEEDS_FARM`.

**What MS1's answer does NOT prove.** The area is DECLARED. MS1 does not check it on a map. The efficiency is what the farmer believes.

**Edge cases**

1. Efficiency unknown: store `null` and `UNKNOWN`. MS4 will then give no gross volume.
2. A plot is archived: `GET` still works for the owner, so old plans stay readable. New plantings on it are refused by MS3 when it sees `archived: true`.

## 11. Proposed project layout

All paths are PROPOSED. They are not paths of an existing repository.

```
ms1-farm-plot/
  pom.xml                      # list of libraries (use the workshop versions)
  Dockerfile                   # how to build the box for this service
  src/main/java/tn/esprit/aquawise/farm/
    controller/                # receives HTTP requests, returns status codes
    dto/                       # JSON shapes that go in and out, with validation
    service/                   # the business rules; no HTTP here
    repository/                # reads and writes ONLY farm_db
    entity/                    # Java classes saved as table rows
    client/                    # small interfaces to call other services
    messaging/                 # event publisher or consumer (only if chapter 9 says so)
    config/                    # security, clients, settings
  src/main/resources/
    application.yml            # name of the service, link to Config Server
  src/test/java/tn/esprit/aquawise/farm/   # tests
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

For MS1, the most important design paper is the answer shape of the two access checks (chapter 7). Five teammates depend on it. Show it to them first.

## 13. Implementation steps AFTER approval

Start this chapter only after the design is approved. Each step is small. Write down the **real** output you see. Never copy an "expected" output into a report as if it happened.

| # | You start with | Small action | Evidence you should see | If it fails |
|---|---|---|---|---|
| 1 | A laptop | Install the tools of the workshops: Java, Git, Docker, an editor. | `java -version` prints a version. | Use the version of the workshops. Ask the team. |
| 2 | The workshop versions of Spring Boot and Spring Cloud | Create an empty Spring Boot project named `ms1-farm-plot`. Add: web, validation, JPA, database driver, Eureka client, Config client, security resource server, Swagger. | The project starts and prints "Started". | Read the first error line. Most often two versions do not match. |
| 3 | The empty project | Add `GET /hello` that returns a short text. | The browser shows the text. | Check the port and the controller annotation. |
| 4 | A running database | Connect to your own database `farm_db`. | The service starts without a database error. | Check the address, the user and the password. |
| 5 | Chapter 6 | Write the first entity and its repository. | A test saves one row and reads it back. | Compare field names with chapter 6. |
| 6 | Chapter 7 | Write the first endpoint with a DTO and validation. | 201 for good JSON, 400 for bad JSON. | Check the validation annotations on the DTO. |
| 7 | A JWT from Keycloak | Protect the endpoints. Read `ownerSub` from the token. | No token gives 401. Another user gives 403. | Check the issuer address (file 00, section 5.4, and the JWT guide). |
| 8 | Eureka and Config Server running | Register the service. Read settings from Config Server. | The service appears on the Eureka page. | Check the service name and the Config Server address. |
| 9 | The Gateway | Add your routes from file 00, section 6. | The same request works through the Gateway. | Check the path pattern. Do not add `/internal/`. |
| 10 | Chapter 7 | Add `GET /internal/plots/{id}/access` and `GET /internal/farms/{id}/access`. | With Ahmed's token: 200. With a second user's token: 403. | Check that you compare with `farm.ownerSub`, not with a body field. |
| 11 | Two test users in Keycloak | Try all public endpoints with both users. | The second user never sees the first user's farm. | Add the owner check to the endpoint you forgot. |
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

"Unit" = one rule tested alone. "Integration" = your service with its database and a token. "Demo" = shown live.

| # | Kind | Scenario | Expected |
|---|---|---|---|
| 1 | Integration | Create a farm with a valid token | 201; `ownerSub` equals the token's `sub` |
| 2 | Integration | Create a farm with another user's ID in the body | 201; the stored owner is still the token's `sub` |
| 3 | Unit | Plot with `areaM2 = 0` or negative | 400 |
| 4 | Unit | `efficiencyFraction = 1.5` | 400 |
| 5 | Unit | Plot without location | Answer uses the farm location, `locationSource = FARM` |
| 6 | Integration | Second user reads the first user's plot | 403, no plot data in the answer |
| 7 | Integration | Unknown plot ID | 404 |
| 8 | Integration | No token | 401 |
| 9 | Unit | Plot areas bigger than the farm area | 409 |
| 10 | Unit | Efficiency not given | Stored as `null`, kind `UNKNOWN`, never 0 |
| 11 | Demo | Access check through the Gateway on `/internal/...` | 404: no route |

## 15. Failure and security scenarios

| What breaks | What the user sees | What MS1 does | No data leak because |
|---|---|---|---|
| `farm_db` is down | "Service unavailable, try again" (503) | Saves nothing | The answer has no data |
| Token expired | 401 | Refuses | Nothing is read |
| Wrong owner | 403 with code `PLOT_NOT_OWNED` | Refuses | The body has no plot fields |
| Unknown ID | 404 | Refuses | — |
| MS1 itself is down | The other services answer 503 for actions that need an owner check | — | They "fail closed": no check, no action |
| Someone calls `/internal/` from outside | 404 at the Gateway | — | No route exists; the service port is not published |

Minimum error body: see file 00, section 5.5.

## 16. Your work, and what you hand to teammates

**You give to teammates**

| Artifact | For whom |
|---|---|
| The JSON of `GET /api/v1/plots/{plotId}` (one good example, one 403, one 404) | Students 3 and 4 |
| The JSON of both access checks | Students 2, 3, 5, 6 |
| Your OpenAPI file (from Swagger) | Everyone |
| A fixed "fake MS1" answer file for their tests | Everyone |
| Two test users and one test farm in the shared demo data | The team |

**Tell the others BEFORE you change:** any field name, any status code, the meaning of `locationSource`, or what `archived` does.

## 17. Safe extensions

**A. Easy, inside MS1 only**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Search my plots by name | Low | Nicer list | None | MS1 | New optional parameter only |
| Readiness answer: "what is missing for a plan?" (area, efficiency, location) | Low | Good demo | None | MS1 | New endpoint, no change to old ones |
| Governorate field on the farm | Low | Nicer display | None | MS1 | Optional field |

**B. Needs a contract discussion**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Plot shape (a list of points) | Medium | Real area | Area could differ from the declared one | MS4 | Keep `areaM2`; add the shape as a new field |
| "Plot archived" event | Medium | Others can react | New event to maintain | MS3, MS4, MS5, MS6 | New routing key; old flows unchanged |
| Second flow value per plot (system flow and source flow) | Low | Better volumes | Confusion with MS5's flow | MS5, MS6 | New field name, clear label |

**C. Needs team and professor approval**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Workers and managers with roles | High | Real farms have staff | Every owner check changes | All services | Do it as a new version of the access answer |
| Farm sharing by invitation | High | Advisers can help | Copies of `ownerSub` in events become wrong | MS5, MS6 | Decide first how copies are checked |
| Map picker with an outside map service | Medium | Easier input | New outside dependency | Front end | Keep manual input as fallback |

## 18. Five-minute defense

**Script (about five minutes, simple English)**

"My service is MS1, Farm and Plot. The problem: every part of AquaWise needs to know which plot, how big, and whose. My service is the one register for that.

It has its own database, `farm_db`, with two tables: farm and plot. No other service reads it.

A request comes like this. Ahmed logs in with Keycloak and gets a token. The browser sends the request to the Gateway. The Gateway sends it to my service. I check the token and read Ahmed's ID from it. I compare it with the owner of the farm. Then I save or answer.

One REST call: MS4 asks me `GET /api/v1/plots/{id}` with Ahmed's token, to get the area. I answer only if Ahmed owns the plot.

One failure: if a second user asks for Ahmed's plot, I answer 403 and send no data.

My tests: owner from token, wrong owner, bad area, missing location, unknown efficiency stored as null.

Why not another design? If every service kept its own plots and owners, they would disagree. One register is simpler and safer."

**Ten questions you may get**

1. Why does MS1 not store passwords?
2. What is the difference between authentication and authorization?
3. Where does `ownerSub` come from?
4. Why can the body not contain the owner?
5. Why do you not delete plots?
6. What happens to the other services when MS1 is down?
7. Why does MS1 have no events?
8. Why is unknown efficiency `null` and not 0?
9. What is the location fallback?
10. Why are `/internal/` paths not in the Gateway?

**Model answers**

1. Keycloak does login. It is in the mandatory stack. One place for passwords is safer.
2. Authentication is "who are you" (Keycloak). Authorization is "is this yours" (MS1).
3. From the `sub` field of the checked JWT.
4. Anyone could type another person's ID. A token is signed; a body is not.
5. Other services keep plot IDs. A deleted plot would break their data. I use `archived`.
6. They refuse actions that need an owner check, with 503. Nothing unsafe happens.
7. Owner checks must be answered now. Events arrive later.
8. Zero is a real value. MS4 would divide by zero. `null` means "we do not know".
9. If a plot has no location, I answer with the farm's location and say so.
10. They are for services only. With no route, the outside cannot reach them.

## 19. Definition of Done

You are done when you can show each line, with real evidence from your own laptop.

- [ ] The service starts with one command and answers `GET /hello`.
- [ ] It uses only its own database `farm_db`.
- [ ] Every endpoint of chapter 7 exists and is in Swagger UI (screenshot).
- [ ] Good input gives 200 or 201. Bad input gives 400 or 422. No token gives 401. Another user gives 403.
- [ ] The tests of chapter 14 run. You keep the real output.
- [ ] The service is in Eureka, reads Config Server, and works through the Gateway.
- [ ] The service runs in Docker Compose with the others.
- [ ] Your commits are regular and carry your name.
- [ ] The README says how to run and test the service.
- [ ] You did not read or write another service's database.
- [ ] You can say the sentence at the end of this chapter without notes.
- [ ] Both access checks answer 200 for the owner and 403 for a second user.
- [ ] Students 2 to 6 have your example JSON files.

**Say it without notes:** "My service solves the question 'whose land is this?'. It receives farm and plot data from the farmer. It stores farms, plots and the owner ID. It sends plot facts and yes-or-no owner answers to the other five services. It uses Spring Boot with its own database because the course asks one service and one database per student. If another service fails, MS1 still works, because MS1 calls nobody."

## 20. Sources, assumptions, open decisions, handoff

**Sources**

| Source | Status |
|---|---|
| Official mini-project presentation (13 slides) | VERIFIED, read on 16 November 2026 |
| Official module sheet | VERIFIED, read on 16 November 2026 |
| Team proposal "AquaWise Technical Architecture Proposal v1" | Read in full. PROPOSED, not approved. |
| Professor's messages to the team; team repository | NOT SEEN by the author |
| Vendor pages listed in file 00, section 13 | VERIFIED on the dates given there |

**Assumptions (ASSUMED)**

- A farm area, when given, is the whole land. Plot areas may not exceed it.
- A plot location falls back to the farm location.
- Plots are archived, not deleted.

**Open decisions**

- Team: accept `PUT .../irrigation-setup` and `GET /internal/farms/{farmId}/access` (file 00, section 7)?
- Team: is `flowLps` of a plot needed in the MVP, or only the flow of a water source in MS5?
- Professor: H2 or MySQL for `farm_db`? One MySQL server for all six?

**Handoff to the next student.** Student 2 (MS2) starts from your access check: it needs `allowed`, `latitude`, `longitude`. Give Student 2 the three example answers (200, 403, 404) first.

**This handbook is a proposed plan. It is not deployed code. No output in it was produced by running a program.**

## Self-test

Try to answer before you look at the answer key below.

1. Who checks Ahmed's password?
2. Ahmed's plot has no latitude. What does MS1 answer for the location?
3. Salma sends `"ownerSub": "ahmed-123"` in a request body. What happens?
4. Why is a plot archived and not deleted?
5. Which services call MS1?
6. What is stored when the efficiency is unknown?

## Answer key

1. Keycloak. MS1 never sees a password.
2. The farm's location, with `locationSource = FARM`.
3. MS1 ignores the body field. It uses the `sub` of Salma's token.
4. Other services keep the plot ID. Deleting would break their data.
5. MS2, MS3, MS4, MS5 and MS6. MS1 calls nobody.
6. `efficiencyFraction = null` and `efficiencyKind = UNKNOWN`. Never 0.
