# MS4 local Gateway demonstration — 2 December 2026

This provisional integration is on `integration/ms4-local-demo`, based on MS4 commit `a690c2b`. The team still needs to choose a shared Gateway and agree how to integrate the branches.

```text
curl -> Gateway 127.0.0.1:8080 -> MS4 127.0.0.1:8084 -> calculator
            |                         |
            +-- fetch registry        +-- register ms4-water-demand
                        \             /
                         Eureka :8761
Angular dev dashboard -> local proxy -> MS4 Actuator and Eureka
```

Emna Dridi supplied the ten files under `Infrastructure/api-gateway` from `origin/emna-dridi` at `48e090ebc94b6decd2d3a610f0d9f1ca208dc7d9`, including both MS5 routes and the MS5-specific random load balancer. The fetched `origin/main` had only Eureka under Infrastructure. The MS4 contribution in this worktree adds one Java DSL route in `ApiGatewayApplication.java` and this guide. The calculation, validation, tests and monitoring dashboard come from the MS4 feature branch.

```java
.route("ms4-water-estimates", r -> r.path("/api/v1/water-estimates/**")
    .uri("lb://ms4-water-demand"))
```

The Gateway selects a registered instance by service ID and forwards the original path and query. The public prefix follows section 6 of the shared integration rules. The default demo exposes the preview using caller-supplied numeric inputs. The later sections describe profile-gated weekly plans and JWT authentication. The internal seasonal API remains proposed. The dashboard uses its direct development proxy.

## Run from PowerShell

Use the repository-relative start and stop scripts in the [MS4 evaluation guide](ms4-evaluation.md). The scripts select JDK 25 for the demo without changing system Java settings, then start Eureka, MS4, Gateway and Angular. Gateway retains its Java 17 compilation target.

Open http://127.0.0.1:8761/ and check that both instances show UP. Then run the preview checks below.

```powershell
$p = '/api/v1/water-estimates/preview?et0=6&kc=1.15&areaM2=5000&efficiency=0.9'
curl.exe -i "http://localhost:8084$p"
curl.exe -i "http://localhost:8080$p"
curl.exe -i ("http://localhost:8080$p" -replace 'efficiency=0.9','efficiency=0')
curl.exe -i -X POST http://localhost:8080/internal/water-estimates/season
curl.exe -i http://localhost:8080/actuator/health
```

## Observed results

| Check | Observed |
|---|---|
| Wrapper verification | MS4 passed 9 calculator tests and 1 HTTP health test. Gateway passed 1 context test. Eureka packaged successfully and has no test sources. |
| Registry | API-GATEWAY UP on 8080 and MS4-WATER-DEMAND UP on 8084, both on loopback. |
| Direct and Gateway preview | Both returned HTTP 200 and identical JSON: `{"etcMm":6.8999999999999995,"cropUseM3":34.5,"grossM3":38.333333333333336}`. |
| Invalid efficiency of zero via Gateway | HTTP 400 from the preview. Efficiency must be greater than zero and at most one. |
| Gateway path boundaries | POST `/internal/water-estimates/season`, GET `/ms4-water-demand/internal/water-estimates/season` and GET `/actuator/health` each returned 404. The MS4 route matches only the business prefix. |
| Discovery on a second port | Eureka listed both 8084 and 8094 as UP. The unchanged Gateway request returned the same HTTP 200 JSON when the load balancer trace selected `http://127.0.0.1:8094/api/v1/water-estimates/preview?...` at 00:17:51 local time. |

If the direct call succeeds before the Gateway can find MS4, check the registry entries, allow the Gateway's registry cache to refresh, then retry. The local demo binds the services to loopback. Authentication and a team deployment remain future decisions. MS5 business calls were outside this run.

## Five sentences for the evaluation

I implemented the MS4 preview that estimates how much water a crop uses.
I added one business route to Emna's existing Gateway.
The Gateway uses Eureka to find MS4 by name and sends it the original request.
For a 5,000 m² plot, the crop uses 34.5 m³, which requires about 38.33 m³ at 90% efficiency.
I verified the same result directly and through the Gateway, and zero efficiency returned HTTP 400.

## Phase 2 — Swagger and OpenAPI

MS4 uses `springdoc-openapi-starter-webmvc-ui:3.0.3`. The official compatibility matrix pairs Boot 4.0.x with Springdoc 3.0.x. The generated specification documents the preview, and its version comes from `info.app.version` (`0.1.0-SNAPSHOT`). [Compatibility matrix](https://springdoc.org/#what-is-the-compatibility-matrix-of-springdoc-openapi-with-spring-boot) · [Springdoc 3.0.3 release](https://github.com/springdoc/springdoc-openapi/releases/tag/v3.0.3)

Build and start the default demo as described in the evaluation guide. Open Swagger UI on port 8084, expand **GET /api/v1/water-estimates/preview**, select **Try it out**, and enter `6`, `1.15`, `5000`, and `0.9` in the matching fields. [Swagger UI](http://localhost:8084/swagger-ui.html) · [OpenAPI JSON](http://localhost:8084/v3/api-docs)

To exercise the server-side 400 response independently of Swagger UI validation, run:

```powershell
curl.exe -i "http://localhost:8084/api/v1/water-estimates/preview?et0=6&kc=1.15&areaM2=5000&efficiency=0"
```

| Phase 2 check | Observed result |
|---|---|
| JDK 25 clean build | 10 tests passed, including 9 calculator tests and 1 Actuator health test. |
| Swagger UI | `/swagger-ui.html` resolved to HTTP 200 HTML, its JavaScript bundle returned 200, and Swagger's config pointed to `/v3/api-docs`. |
| Generated OpenAPI | HTTP 200 with OpenAPI 3.0.1, four required numeric query parameters with bounds, three required response fields, and 200 and 400 responses. The preview is the sole documented operation. |
| Valid request | HTTP 200 directly and through the Gateway with identical JSON `{"etcMm":6.8999999999999995,"cropUseM3":34.5,"grossM3":38.333333333333336}`. |
| Invalid requests | Direct HTTP 400 for zero efficiency, non-numeric ET0, and omitted efficiency. |
| Discovery and route boundaries | Eureka listed MS4 and the Gateway as UP. Direct MS4 health returned 200. Swagger UI, OpenAPI JSON/config, Actuator health and the internal seasonal path returned 404 through port 8080. |

## Provider contract comparison from Phase 2

Use [handbook sections 6–10](../References/04_MS4_Water_Demand_Estimates_Student_Handbook.md) and the [shared rules](../References/00_AquaWise_Shared_Integration_Rules.md) as the proposed contract. The fetched provider source shows these gaps.

| Provider | Code in the fetched branches | Contract to agree |
|---|---|---|
| MS1 | `origin/yesmine/ms1-openfeign` at `bd26e6c` has `GET /farms/{id}` with numeric farm IDs and farm area in hectares. In the separate `origin/Nour-MS3` tree, `GET /api/v1/plots/{id}` returns plot area in m², coordinates, and nested irrigation setup. It uses numeric plot IDs and returns 404 for a failed owner lookup. | Agree on plot and farm IDs, the efficiency/coordinate shape, and ownership error semantics. The handbook assumes UUIDs and a 403 on denied ownership. |
| MS2 | `origin/ms2-envi-and-alerts` at `a114450` serves plot and farm weather snapshots. Its climate fixture has monthly rain, and one snapshot cannot supply a daily time series. The alternate tree has `GET /api/v1/environment/plots/{plotId}/weather?from=&to=` with ET0, provider, timestamp and staleness, but its weather DTO omits daily rain. | Agree on the daily ET0 and rain feed (the handbook proposes `GET /internal/weather/daily` by coordinates), plus monthly historical LOW/TYPICAL/HIGH ET0 totals for seasonal estimates. |
| MS3 | The top-level MS3 module on `origin/Nour-MS3` at `b0a2d7f` serves `/hello`. The separate `implementation/backend/services` tree on that branch has stage-based Kc and active crop by numeric plot ID with a caller-supplied stage. | Agree on `GET /internal/plantings/{id}/kc` with a date range and per-day Kc, owner access, plot/farm IDs and crop profile version. |

The separate implementation tree also has an alternate MS4 contract. Its weekly POST accepts numeric `plotId`, `stage`, and `from`. Its public `POST /api/v1/water-estimates/seasonal` aggregates stored daily estimates. The handbook calls for a weekly POST keyed by `plantingId` and an internal seasonal scenario based on historical ET0. Confirm the canonical contracts and Eureka service IDs before adopting the alternate clients or schema.

## Phase 3 — Weekly plans and persistence

The default demo starts without a database. The opt-in `weekly-plans` profile enables Flyway, JPA and the weekly controller. HTTP POST creates a plan revision and returns 201 with its `Location`. HTTP GET by plan ID returns the latest committed revision for the authenticated owner. Both appear in the direct MS4 Swagger UI when the profile is active. The weekly controller takes its owner from the server-supplied principal. Phase 4 adds JWT validation and the Feign adapters under the additional `weekly-feign` profile. The test fixtures live in `src/test` and carry `demoData=true`.

### Database model

```mermaid
erDiagram
    WATER_PLAN ||--o{ WEEK_ESTIMATE : revisions
    WEEK_ESTIMATE ||--|{ DAILY_ESTIMATE : days
    WATER_PLAN {
        char36 plan_id PK
        bytes owner_sub
        char36 planting_id
        date start_date
        int latest_revision
    }
    WEEK_ESTIMATE {
        char36 id PK
        char36 plan_id FK
        int revision
        date end_date
        decimal area_m2
        decimal efficiency_fraction
        bool published
    }
    DAILY_ESTIMATE {
        bigint id PK
        char36 week_id FK
        date estimate_date
        decimal et0_mm
        decimal kc
        decimal rain_mm
        decimal etc_mm
        decimal crop_use_m3
        decimal gross_m3
    }
```

`V1__weekly_water_plans.sql` provisions the tables in the MS4-owned `water_estimate_db` schema. The owner, planting and start date form a unique business key. Each plan has unique revision numbers and each revision has one row per date. The revision stores the plot and farm IDs, crop code and profile version, weather provider, fetch timestamp and stale indicator, the method version, creation timestamp and fixture label. Owner subjects use exact byte comparison, and timestamps use UTC. MySQL Connector/J 9.7.0, Flyway 11.14.1 with the MySQL module, and Spring Data JPA 4.0.8 resolve from the Spring Boot 4.0.9 dependency management. Hibernate validates the Flyway schema. [Spring Boot Flyway setup](https://docs.spring.io/spring-boot/how-to/data-initialization.html)

### Calculation and revision sequence

```mermaid
sequenceDiagram
    participant Client
    participant MS4
    participant MS3
    participant MS1
    participant MS2
    participant DB as water_estimate_db
    Client->>MS4: POST week with authenticated principal
    MS4->>MS3: Planting and Kc per date
    MS4->>MS1: Plot area, coordinates and efficiency
    MS4->>MS2: Dated ET0, rain and forecast provenance
    MS4->>MS4: Validate values and calculate one result per day
    MS4->>DB: Begin transaction, upsert and lock plan identity
    MS4->>DB: Advance revision and insert week plus days
    DB-->>MS4: Commit
    MS4-->>Client: 201 with plan and Location
    Client->>MS4: GET week by plan ID
    MS4->>DB: Check owner and read latest revision
    MS4-->>Client: 200 with stored inputs and results
```

The three provider calls are represented by test fixtures in Phase 3. For each date, MS4 multiplies ET0 by Kc, converts that depth over the plot into cubic metres, and divides by efficiency when declared. Rain is displayed separately. Missing ET0 or Kc yields a dated 422 error. Missing required provenance, rain, area or location also blocks the save. Stale weather is accepted with its flag and timestamp. Efficiency must be greater than zero and at most one when supplied. Unknown efficiency produces null gross volumes and `UNKNOWN` labels. Decimal multiplication and the conversion to cubic metres are exact. A nonterminating gross-volume quotient uses 30 decimal places with half-even rounding for storage, and weekly totals sum the stored precision before any display rounding.

One transaction serializes writers on the plan identity and commits the revision counter, header and daily rows together. A failed row write rolls everything back. Older revisions remain stored, and each revision starts with `published=false`. Seasonal calculations and event publication are planned.

### Database setup and verification

On a MySQL instance dedicated to this use, have the database administrator provision `water_estimate_db` and a user scoped to that schema with the rights needed for migrations and data access. From the integration worktree, set `JAVA_HOME` to your JDK 25 installation for this terminal and supply the database credentials as environment variables. The following assumes the built JAR and MySQL's default InnoDB engine.

```powershell
$env:MS4_DB_URL = 'jdbc:mysql://127.0.0.1:3306/water_estimate_db'
$env:MS4_DB_USER = '<your MS4 database user>'
$env:MS4_DB_PASSWORD = '<provide the password for this terminal session>'
& "$env:JAVA_HOME\bin\java.exe" -jar Backend/water-demand-service/target/water-demand-service-0.1.0-SNAPSHOT.jar --spring.profiles.active=weekly-plans --server.address=127.0.0.1
```

Use the default profile for a live preview and Gateway demonstration. Use the evaluation guide’s `-TestsOnly` command for the reproducible weekly demonstration. The 18 weekly integration tests use H2 2.4.240 in MySQL mode and apply V1 through Flyway. They verify rows in the database, retrieval in a separate request without contacting providers, rollback on a real uniqueness constraint, concurrent revision allocation, ownership, validation and the active Swagger routes. The complete JDK 25 suite passed 28 tests. MySQL startup and restart retrieval remain pending because no MySQL server or Docker engine was available.

In the seven-day HTTP test, the request body was `{"plantingId":"7b0c0000-0000-4000-8000-000000000012","startDate":"2027-07-05","days":7}`. The test principal was `fixture-owner`. The response returned 201, one stable UUID in `Location`, revision 1, and seven rows. The per-day crop use was 34.5 m³ and gross volume was approximately 38.333333 m³. Weekly crop use was 241.5 m³, weekly gross volume was approximately 268.333333 m³, and forecast rain was 70 mm for this fixture.

The live default-profile run registered MS4 and the Gateway as `UP` in Eureka. Direct and Gateway preview calls both returned 200 with identical results, and zero efficiency through the Gateway returned 400. Direct Swagger UI, OpenAPI JSON and health returned 200. The weekly POST returned 404 both directly and through the Gateway. Swagger UI, OpenAPI JSON, Actuator health and the internal seasonal path returned 404 through the Gateway.

## Phase 4 — Synchronous provider calls

MS4 has a typed OpenFeign client for each weekly provider. Spring Cloud 2025.1.4 resolves OpenFeign and LoadBalancer 5.0.4. The clients declare Eureka service IDs and no URLs. Spring Cloud LoadBalancer resolves an instance and sends each request to that service. The weekly service still validates all provider input and calculates the plan before opening its database transaction. An existing plan is read from the database without any provider calls. [Spring Cloud OpenFeign reference](https://docs.spring.io/spring-cloud-openfeign/reference/5.0/spring-cloud-openfeign.html)

| ID | Provider and HTTP contract | MS4 behavior |
|---|---|---|
| C4 | `ms1-farm-plot`, `GET /api/v1/plots/{plotId}` | Reads UUID `id` and `farmId`, `areaM2`, latitude, longitude, `irrigationMethod`, and nullable `efficiencyFraction` with `efficiencyKind`. Checks both IDs against the planting. Null efficiency with kind `UNKNOWN` leaves gross demand null. |
| C5 | `ms2-agro-environment`, `GET /internal/weather/daily?lat=&lon=&from=&to=` | Sends the plot coordinates and inclusive ISO date range. Checks the echoed coordinates and daily `FORECAST` kind. Uses ET0 and rain for each date and preserves provider, UTC fetch time, stale flag and `demoData`. |
| C6 | `ms2-agro-environment`, proposed `GET /api/v1/climate/historical?lat=&lon=&from=&to=` | The contract describes monthly historical LOW/TYPICAL/HIGH ET0 totals and the years used. Date granularity, response JSON shape and missing-month conventions still need confirmation. No decoder or call is registered for C6. |
| C7 | `ms3-crop-suitability`, `GET /internal/plantings/{id}/kc?from=&to=` | Checks the returned planting UUID and reads plot and farm UUIDs, crop code, `profileVersion`, source, and daily date, stage and Kc. Rejects duplicate or out-of-range dates before calculation. |

```mermaid
sequenceDiagram
    participant Client
    participant MS4
    participant MS3 as MS3 via discovery
    participant MS1 as MS1 via discovery
    participant MS2 as MS2 via discovery
    participant DB as MS4 database
    Client->>MS4: POST week with bearer JWT
    MS4->>MS4: Validate JWT and derive owner from sub
    MS4->>MS3: C7 planting UUID and dates
    MS3-->>MS4: Planting, plot and farm IDs, daily Kc
    MS4->>MS1: C4 plot UUID
    MS1-->>MS4: Plot and farm IDs, area, coordinates, efficiency
    MS4->>MS2: C5 coordinates and dates
    MS2-->>MS4: Daily ET0, rain and provenance
    MS4->>MS4: Validate inputs and calculate one value per day
    MS4->>DB: Save plan revision and days in one transaction
    MS4-->>Client: 201 Created
```

The connection timeout is 3 seconds and the read timeout is 5 seconds. Feign and the load balancer issue no automatic retry, and Feign does not follow redirects. MS4 returns the shared `code`, `message`, and `missing` error body. Missing inputs or incompatible provider payloads return 422, downstream 401/403/404 keep their status, and a timeout, discovery failure or upstream server error returns 503. A provider failure stops plan creation before any write.

### Activation and authentication

Activate both `weekly-plans` and `weekly-feign` for a provider-connected deployment. Along with the MS4 database variables above, supply `MS4_JWT_ISSUER_URI` and `MS4_JWT_AUDIENCE` using the team's resource-server configuration. Only the weekly paths use the stateless JWT filter chain. Feign forwards the token from the validated JWT principal and checks that its subject matches the plan owner. An owner header or body field has no role. The team still needs to configure and verify the issuer, audiences accepted by all services, token forwarding across the Gateway, and provider-side ownership checks with real credentials. [Spring Security JWT resource server reference](https://docs.spring.io/spring-security/reference/7.0/servlet/oauth2/resource-server/jwt.html)

### Provider confirmations

These rows reflect the fetched branch sources. The documented weekly endpoints have no compatible runnable provider implementation in those branches, so the branch services were evaluated by source inspection.

| Owner | Actual branch contract and incompatibility | Smallest change to confirm |
|---|---|---|
| Yesmine Fattoum (MS1) | `origin/yesmine/ms1-openfeign` at `bd26e6c` has `GET /farms/{id}` with a numeric farm ID and `areaHectares`. The alternate tree on `origin/Nour-MS3` has a plot lookup by numeric ID with a coordinate string and nested `irrigationSetup`. | Provide C4 on `ms1-farm-plot` with canonical plot/farm UUIDs, explicit m² and numeric coordinates, the flat irrigation fields, and the agreed ownership behavior. |
| Ghada Khadhraoui (MS2) | `origin/ms2-envi-and-alerts` at `a114450` serves demonstration snapshots at `/api/v1/environment/plots/{id}` and `/api/v1/environment/farms/{farmId}/weather` using UUID fixtures. The response nests `weatherSnapshot` and `climateSummary`. The alternate dated weather route is plot-scoped and omits daily rain. The current monthly climate DTO carries rain. | Provide C5 with the dated ET0 and rain series plus forecast provenance. For C6, agree on the request dates and the monthly ET0 response schema and coverage rules. |
| Noor Al Yaqeen Babay (MS3) | `origin/Nour-MS3` at `b0a2d7f` has top-level `GET /hello`. The alternate `GET /api/v1/crops/plots/{plotId}/active?stage=` takes a numeric plot ID and one stage and returns a single Kc. | Provide C7 on `ms3-crop-suitability` for a planting UUID and date interval, with the owned planting's metadata and Kc per day. |

### Verification

All 38 MS4 tests passed on JDK 25, including 10 Feign HTTP contract tests. The test suite sends real outbound HTTP requests to three isolated loopback servers. A test-only discovery registry maps the production service IDs to ephemeral ports and exercises the Spring Cloud load balancer. An ephemeral RSA key signs the test JWT. The resource server verifies the signature, issuer and audience, and each server receives the same validated bearer token. The tests cover all three GET paths, query parameters, call order, a seven-day 201, a database read with no provider requests, 401/403/404, missing ET0 and Kc, unknown efficiency, mismatched IDs and invalid JSON, 503, timeout and blocked redirects. Failed calls leave all three H2 tables empty.

With the synthetic forecasts, the actual successful Feign test returned seven rows, crop use of 241.5 m³, gross demand of approximately 268.333333 m³, and 70 mm forecast rain with `demoData=true` and `weatherStale=true`. These tests use H2 with Flyway. Teammate-service HTTP, real Keycloak and MySQL verification are pending.

The live default-profile smoke test registered MS4 and the Gateway as UP in Eureka. Direct and Gateway preview calls returned 200 with identical JSON, and zero efficiency through the Gateway returned 400. Direct Swagger UI, OpenAPI JSON, Actuator health and info returned 200. The Gateway returned 404 for the disabled weekly POST, the internal seasonal POST, Swagger, OpenAPI and Actuator health. The three smoke-test processes were stopped afterward.
