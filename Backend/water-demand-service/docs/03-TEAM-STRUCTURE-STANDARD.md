# 03 · Standard structure of one AquaWise microservice

**For:** every service owner. MS4 follows it and can be used as the example. It is a **proposal**: each owner decides
for their service; nobody has to move code before the checkpoint. Shared files (Gateway, compose, realm…) are covered
by [SHARED-INFRASTRUCTURE-STANDARD.md](SHARED-INFRASTRUCTURE-STANDARD.md).

## 1. Directory tree

```
Backend/<service-folder>/
├── pom.xml                                   parent spring-boot-starter-parent, Java 17
├── README.md                                 what it does, API table, how to run and test
├── docs/                                     contracts with each partner service, defense notes
└── src/
    ├── main/
    │   ├── java/tn/aquawise/<service>/
    │   │   ├── <Service>Application.java     @SpringBootApplication (+ @EnableFeignClients, @EnableScheduling if used)
    │   │   ├── controller/                   HTTP only
    │   │   ├── service/                      business rules
    │   │   ├── calculator/                   pure math, no Spring needed (only if you have formulas)
    │   │   ├── repository/                   database access
    │   │   ├── entity/                       @Entity = one table
    │   │   ├── dto/
    │   │   │   ├── request/                  JSON received (records)
    │   │   │   └── response/                 JSON returned (records)
    │   │   ├── client/
    │   │   │   └── ms1/ ms2/ …               one @FeignClient per provider, its records inside
    │   │   ├── messaging/
    │   │   │   ├── event/                    message records
    │   │   │   ├── publisher/                RabbitTemplate / outbox
    │   │   │   └── consumer/                 @RabbitListener
    │   │   ├── config/                       @Configuration: OpenAPI, RabbitMQ exchange and queues
    │   │   ├── security/                     SecurityFilterChain, Keycloak role converter
    │   │   └── exception/                    custom exceptions + @RestControllerAdvice
    │   └── resources/
    │       ├── application.properties        local defaults (see the shared standard, section 3)
    │       ├── application-docker.properties Config Server import
    │       └── application-hello-demo.properties
    └── test/
        ├── java/tn/aquawise/<service>/       same packages as main
        │   ├── calculator/ service/          unit tests (no Spring, or mocks)
        │   ├── integration/                  @SpringBootTest: HTTP, security, database, fake providers
        │   └── messaging/                    event JSON, outbox, listener
        └── resources/application-test.properties   H2, no Eureka, no Config Server, no RabbitMQ
```

Do not create empty packages: a service without messaging has no `messaging/`.

## 2. What goes where

| Package | Contains | Must not contain |
|---|---|---|
| `controller` | `@RestController`, paths, status codes (`@ResponseStatus`, `ResponseEntity.created`), Swagger annotations, `Principal` → owner | business rules, repository or Feign calls |
| `service` | rules, order of calls, ownership checks, transactions, mapping entity ↔ response | HTTP details (headers, status annotations) |
| `calculator` | formulas with units in the names (`etcMm`, `cropUseM3`) | Spring beans that call the network |
| `repository` | `JpaRepository` interfaces, `EntityManager` code, locks | business decisions |
| `entity` | `@Entity`, `@Table(name = "snake_case")`, columns, constraints | JSON annotations for the API |
| `dto/request`, `dto/response` | Java `record`s with `@Schema` (example, unit) and validation | entities |
| `client/msN` | `@FeignClient(name = "<eureka-name>", contextId = "...")`, records of the provider answer | URLs, error mapping logic (that goes in a service or a provider adapter) |
| `messaging/event` | event record + type constants | sending code |
| `messaging/publisher` | outbox save + send + retry | business rules |
| `messaging/consumer` | `@RabbitListener`, dedup by `eventId` | long calls to other services |
| `config` | `@Bean`s: OpenAPI, exchange, queues, bindings | security |
| `security` | `SecurityFilterChain`, `realm_access.roles` → `ROLE_x`, JSON 401/403 | business rules |
| `exception` | `ApiException(status, code, message)`, `@RestControllerAdvice` → `{"code","message","missing"}` | — |

## 3. Naming conventions

| Kind | Name | MS4 example |
|---|---|---|
| Controller | `<Resource>Controller` | `WeeklyPlanController` |
| Service | `<Resource>Service` | `WeeklyPlanService` |
| Repository | `<Entity>Repository` (or `<Resource>Store` when it uses `EntityManager`) | `WaterPlanRepository`, `WeeklyPlanStore` |
| Entity | singular noun; table in snake_case | `WeekPlan` → `week_plan` |
| Request / response | `<Resource>Request`, `<Resource>Response` | `WeeklyPlanRequest`, `WeeklyPlanResponse` |
| Feign client | `<ProviderDomain>Client`, package `client/msN` | `client/ms1/FarmPlotClient` |
| Event | type `<Thing><PastVerb>`, key `domain.thing.verb` | `WaterPlanCreated` / `water.plan.created` |
| Queue | `<consumer>.<topic>` | `ms5.water-plan` |
| Error code | `UPPER_SNAKE`, provider prefix for provider errors | `PLAN_NOT_FOUND`, `WEATHER_UNAVAILABLE` |
| Test | `<Thing>Test`, method names say the rule | `deleteHidesThePlanKeepsItsHistoryAndPublishesDeleted` |
| REST paths | `/api/v1/<plural-resource>` for users, `/internal/<resource>` for services | `/api/v1/water-estimates/week`, `/internal/water-estimates/season` |
| Fields | camelCase with the unit at the end | `areaM2`, `et0Mm`, `grossM3`, `efficiencyFraction` |

## 4. Ten rules

1. One public top-level class per file. Constructor injection only.
2. Controllers call services only; services call repositories and clients.
3. Entities are never returned as JSON: map them to a response record.
4. The owner is the token `sub` (`Principal.getName()`). Never trust an owner from a header or a body.
5. Feign clients use the Eureka **name**, never a URL, and forward the `Authorization` header.
6. Provider errors: 401→401, 403→403, 404→404, 422→422, 5xx or timeout→503. Never save a partial result.
7. Error JSON: `{"code": "...", "message": "...", "missing": [...]}`.
8. Events carry `eventId`, `eventType`, `schemaVersion`, `occurredAt`, `producer`; consumers drop a known `eventId`.
9. CRUD status codes: POST 201 + `Location`, GET 200, PUT 200, DELETE 204, unknown 404, other owner 403.
10. Every rule has a test; run `.\mvnw.cmd -pl Backend/<folder> test` before each push.

## 5. Small examples

```java
// controller: HTTP only
@PostMapping("/api/v1/water-sources")
public ResponseEntity<WaterSourceResponse> create(@Valid @RequestBody WaterSourceRequest request, Principal principal) {
    WaterSourceResponse created = sources.create(principal.getName(), request);
    return ResponseEntity.created(URI.create("/api/v1/water-sources/" + created.id())).body(created);
}
```

```java
// client: one interface per provider, records inside
@FeignClient(name = "ms1-farm-plot", contextId = "ms1-farm-plot")
public interface FarmPlotClient {
    @GetMapping("/internal/farms/{farmId}/access")
    FarmAccess checkFarmAccess(@PathVariable("farmId") UUID farmId, @RequestHeader("Authorization") String token);
    record FarmAccess(UUID farmId, String ownerSub, boolean allowed) {}
}
```

```java
// service: map a provider failure, never save half a result
try { return farms.checkFarmAccess(farmId, token); }
catch (FeignException e) {
    throw new ApiException(switch (e.status()) {
        case 401 -> HttpStatus.UNAUTHORIZED; case 403 -> HttpStatus.FORBIDDEN; case 404 -> HttpStatus.NOT_FOUND;
        default -> HttpStatus.SERVICE_UNAVAILABLE;
    }, "FARM_CHECK_FAILED", "MS1 did not confirm the farm.");
}
```

```java
// security: Keycloak realm roles → ROLE_x
converter.setJwtGrantedAuthoritiesConverter(jwt -> {
    Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
    Collection<?> roles = realm == null ? List.of() : (Collection<?>) realm.getOrDefault("roles", List.of());
    return roles.stream().map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role)).toList();
});
```

## 6. The MS4 tree as a worked example

```
tn/aquawise/waterdemand/
├── WaterDemandApplication.java
├── calculator/   WaterDemandCalculator
├── client/       FeignWeeklyPlanProvider · ms1/FarmPlotClient · ms2/WeatherClient, ClimateClient · ms3/CropSuitabilityClient
├── config/       OpenApiConfig, RabbitConfig
├── controller/   HelloController, WaterDemandController, WaterPlanController, WeeklyPlanController, SeasonEstimateController
├── dto/request/  WaterPlanRequest, WeeklyPlanRequest, WeeklyPlanUpdateRequest, SeasonEstimateRequest, SeasonScenario
├── dto/response/ ApiError, WaterDemandPreviewResponse, WaterPlanResponse, WeeklyPlanResponse, SeasonEstimateResponse
├── entity/       WaterPlan, WeekPlan, WeekEstimate, DailyEstimate, PlanEvent
├── exception/    ApiException, ProviderException, WeeklyPlanExceptionHandler
├── messaging/    event/WaterPlanEvent · publisher/PlanOutbox
├── repository/   WaterPlanRepository, PlanEventRepository, WeeklyPlanStore
├── security/     SecurityConfig, KeycloakRoleConverter
└── service/      WaterDemandPreviewService, WaterPlanService, ForecastEt0Service, SeasonEstimateService,
                  WeeklyPlanService, WeeklyPlanProvider, WeeklyPlanMapper
```

Tests: `calculator/`, `service/`, `integration/` (Feign HTTP with fake providers, security, weekly CRUD on H2),
`messaging/publisher/`. Details: [02-CODE-MAP.md](02-CODE-MAP.md).
