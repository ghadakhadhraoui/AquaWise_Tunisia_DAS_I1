# MS4 defense guide (simple English)

MS4 is the service of Omar Hlal. Folder: `Backend/water-demand-service`.
In this guide, `ms4/` means `Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand/`.
In VS Code or IntelliJ, open a file by its name: `Ctrl+P`, or `Shift` twice.

## 1. MS4 in one minute

**A farmer asks: how many m³ of water does my crop need?** MS4 answers for one day, one week or a season.

```
ETc (mm)      = ET0 (mm) × Kc
crop use (m³) = ETc × area (m²) / 1000
gross (m³)    = crop use / efficiency
```

- **ET0**: water that a grass field loses in one day. It comes from the weather (MS2).
- **Kc**: a number for the crop and its age. It comes from MS3.
- **Area and efficiency**: they come from the plot (MS1).

**Example to learn by heart:** ET0 6 mm, Kc 1.15, 5000 m², efficiency 0.9.
6 × 1.15 = **6.9 mm**. 6.9 × 5000 / 1000 = **34.5 m³**. 34.5 / 0.9 = **38.33 m³**.

Show it: Swagger of MS4, `GET /api/v1/water-estimates/preview`. The code is `ms4/calculator/WaterDemandCalculator.java`.

## 2. Follow one request

"Calculate a weekly plan", from the button to the database:

| Step | File | Method |
|---|---|---|
| 1. The button sends the request | `Frontend/src/app/features/season.ts` | `week` |
| 2. The Gateway checks the token and finds MS4 | `Backend/api-gateway/.../GatewaySecurity.java`, `application.properties` | route `routes[3]` |
| 3. MS4 checks the token again | `ms4/security/SecurityConfig.java` | `api` |
| 4. The controller reads the JSON | `ms4/controller/WeeklyPlanController.java` | `create` |
| 5. The service applies the rules | `ms4/service/WeeklyPlanService.java` | `create` |
| 6. It asks MS3, MS1, MS2 | `ms4/client/FeignWeeklyPlanProvider.java` | `planting`, `plot`, `weather` |
| 7. It calculates each day | `ms4/calculator/WaterDemandCalculator.java` | `calculateDay` |
| 8. It saves plan, days and event together | `ms4/repository/WeeklyPlanStore.java` | `save` |
| 9. It sends the event | `ms4/messaging/publisher/PlanOutbox.java` | `send` |

**Sentence to say:** "The controller only knows HTTP. The service knows the rules. The repository knows the database."

## 3. Where is ...?

| Topic | Open | What to show |
|---|---|---|
| **Gateway routing** | `Backend/api-gateway/src/main/resources/application.properties` | `uri=lb://ms4-water-demand`, `StripPrefix=1` |
| **Eureka** | `Backend/water-demand-service/src/main/resources/application.properties` | `spring.application.name=ms4-water-demand`. Then <http://localhost:8761> |
| **Config Server** | `Backend/config-server/src/main/resources/shared/ms4-water-demand.properties` | `ms4.outbox.every=PT20S`. MS4 reads it because of `application-docker.properties` |
| **Keycloak realm** | `Documentation/aquawise-realm.json` | clients `aquawise-angular`, `aquawise-postman`; roles `farmer`, `viewer` |
| **JWT** | `ms4/security/SecurityConfig.java`, `KeycloakRoleConverter.java` | 401, 403, `realm_access.roles` becomes `ROLE_farmer` |
| **Controller** | `ms4/controller/WeeklyPlanController.java` | `@PostMapping`, 201 and `Location` |
| **Service** | `ms4/service/WeeklyPlanService.java` | `create`, `ownedPlan` |
| **Repository** | `ms4/repository/WeeklyPlanStore.java` | `@Transactional save` |
| **Entity** | `ms4/entity/WeekPlan.java`, `WeekEstimate.java`, `DailyEstimate.java` | `@Table`, unique keys |
| **OpenFeign** | `ms4/client/ms3/CropSuitabilityClient.java` | a name, no address |
| **RabbitMQ publisher** | `ms4/messaging/publisher/PlanOutbox.java` | exchange `aquawise.events` |
| **RabbitMQ consumers** | `IrrigationInbox.java` in MS5 (`receivePlan`), `JournalMessaging.java` in MS6 (`receive`) | `@RabbitListener` |
| **Docker** | `Backend/Dockerfile`, `Backend/docker-compose.yml` (service `ms4`) | `MODULE`, `depends_on`, own database user |
| **Swagger** | <http://localhost:18080/ms4/swagger-ui/index.html> | `ms4/config/OpenApiConfig.java` |
| **Errors** | `ms4/exception/WeeklyPlanExceptionHandler.java` | `ApiException` has a status and a code |
| **Metrics** | `ms4/config/MetricsConfig.java` | `aquawise_outbox_waiting` in Grafana |

## 4. The tables of MS4 (`water_estimate_db`)

| Table | One row is | Important |
|---|---|---|
| `week_plan` | one plan: owner, planting, first day | unique key: the same request never makes two plans |
| `week_estimate` | one revision, with its inputs | unique `plan_id` + `revision` |
| `daily_estimate` | one day of a revision | ET0, Kc, m³ |
| `water_plan` | one single-day plan | |
| `plan_event` | one event to send | `published` false = still waiting (outbox) |
| `seasonal_estimate` | one saved season, with all inputs | unique fingerprint: a double click saves once |
| `seasonal_estimate_month` | one month of one scenario | LOW, TYPICAL, HIGH |

Look inside (the password stays in the container):

```
docker exec -it aquawise-ms4-complete-mysql-1 sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" water_estimate_db'
select revision, end_date, event_id from week_estimate limit 5;
```

## 5. The three ideas that give value

**Revision history.** A new calculation does not erase the old one. It makes revision 2, 3, 4... Method: `WeeklyPlanStore.save`.
Why? The farmer can see what changed. MS5 and MS6 receive `water.plan.revised`.

**Transactional outbox.** The plan and its event are saved in **one transaction**. Then the event is sent.
If RabbitMQ is stopped, the plan is still saved and `sendAgain` sends the event later, every 20 seconds.
Without it, a plan could exist while MS5 never hears about it.

**Seasonal history.** MS4 can save a season with its inputs (climate years, Kc, area, efficiency) and compare two seasons.
Files: `SeasonalHistoryService.java`, `SeasonalComparison.java`. Why save the inputs? The climate period changes every year and a
harvested crop has no Kc any more. The saved season must still be readable.
The comparison **lists** what changed. It does not say which change is the cause, because several inputs can change together.

## 6. Questions of a professor

| Question | Short answer |
|---|---|
| Why microservices? | Each student owns one service and one database. One service can stop and the others still work. |
| What does the Gateway do? | One entrance. It checks the token, finds the service in Eureka and removes the first word of the path. |
| What is `lb://`? | "Load balanced". The Gateway asks Eureka for an address of this name. |
| What happens if Eureka stops? | The services know the last addresses for a short time. New ones cannot be found. |
| Why does MS4 check the token again? | MS5 calls MS4 directly, not through the Gateway. |
| 401 or 403? | 401: I do not know who you are. 403: I know you, but you are not allowed. |
| How do you know the owner? | From `sub` in the signed token, never from the JSON body. |
| Why OpenFeign for Kc and RabbitMQ for the plan? | MS4 needs Kc now to calculate. MS5 needs the plan, but the farmer does not have to wait for MS5. |
| What if MS3 is stopped? | 503 `CROP_SERVICE_UNAVAILABLE`, and nothing is saved. Never half a plan. |
| Can an event arrive twice? | Yes. MS5 and MS6 remember the `eventId` and ignore the second one. |
| What if ET0 is missing? | 422 `ET0_MISSING` with the dates. A missing value is not zero. |
| Two clicks at the same time? | A unique key and a row lock: one plan, revisions 1 and 2. |
| Why soft delete? | The history stays in the database. The API answers 404. |
| Why `BigDecimal`? | Exact decimals. `double` makes small errors. |
| What does `@Transactional` do? | Everything in the method is saved, or nothing. |
| What is the Config Server for? | Settings outside the code, in one place. Without it, MS4 still starts with its own file (`optional:`). |
| Is the seasonal result a forecast? | No. It uses ten past years: a low, a typical and a high year. |
| Is the leaf result a diagnosis? | No. It is an experiment, it did not pass our field test, and it is off by default. |

## 7. Change the code live

All five were tried on 30 December 2026. Practise on a copy: `git switch -c practice`.
Run the tests after each change: `.\mvnw.cmd -pl Backend/water-demand-service test` (97 tests, about one minute, Java 17 needed).
See it in Docker: `docker compose -f Backend/docker-compose.yml up -d --build --no-deps --wait ms4`.

**1. Allow 10 days instead of 7.** `ms4/service/WeeklyPlanService.java`, method `endDate`: `request.days() > 7` becomes `> 10`,
and change the text. Two tests fail: `rejectsInvalidDayCount...` and `updateChecksTheOwner...`. **That is correct:** they protect
the old rule, so they must change too. The button in the site also stops at 7.

**2. Refuse an efficiency below 30 %.** `WeeklyPlanService.java`, method `create`: replace `efficiency.signum() <= 0` by
`efficiency.compareTo(new BigDecimal("0.3")) < 0`. All tests stay green.

**3. Add the total in litres.** `ms4/dto/response/WeeklyPlanResponse.java`: in `Totals`, add `BigDecimal grossLiters` after
`grossKind`. `ms4/service/WeeklyPlanMapper.java`: add the last argument
`grossKnown ? sum(days, WeeklyPlanResponse.Day::grossM3).multiply(BigDecimal.valueOf(1000)) : null`. It appears in Swagger.

**4. Shorter labels.** `ms4/service/SeasonalHistoryService.java`: `LABEL_LIMIT = 100` becomes `50`.

**5. Let `viewer` read weekly plans.** `ms4/security/SecurityConfig.java`, after `.requestMatchers(PUBLIC_PATHS).permitAll()`:

```java
.requestMatchers(HttpMethod.GET, "/api/v1/water-estimates/week/**").hasAnyRole("farmer", "viewer")
```

Import `org.springframework.http.HttpMethod`. **Trap:** the Gateway still answers 403, because `GatewaySecurity.java` asks for
`farmer` everywhere. And a viewer owns no plan, so MS4 answers 403 `PLAN_NOT_OWNED`. Say this before the professor does.

**Without a rebuild:** change `ms4.outbox.every` in the Config Server file, then rebuild `config` and restart `ms4`.

To undo everything: `git restore .`

## 8. Contributions in Git

Only facts from `git log`. Show them with:

```
git log --author=omarhlal49 --date=short --format="%h %ad %s"
git log --oneline -- Backend/water-demand-service
```

| Commit | Date | Work |
|---|---|---|
| `883ed50` | 25 Nov 2026 | First calculator, preview API, Actuator |
| `90e4ab3`, `2477041`, `a6e932a`, `015df4f` | 2 Dec 2026 | OpenAPI, weekly plans, Feign, Gateway route, site and launcher (branches `feature/ms4-water-demand` and `feature/aquawise-product-ui`) |
| `b57dee1`, `bbc777a`, `b2fde81` | 29 Dec 2026 | Layers, update, delete, revisions, documentation |
| `fc45a29`, `8b49969`, `d286fb7` | 30 Dec 2026 | Edit and delete in the site, deletion in MS6, live checks |
| `b36f500`, `f405708` | 30 Dec 2026 | Seasonal history and comparison |
| later commits of 30 Dec 2026 | | Efficiency fix, new interface, leaf experiment, final audit |

**Say honestly:**

- `79b6d3a`, `cbefa9b` and `c114383` bring in the work of teammates. The author of the commit is not the author of all these files.
- The commits of 30 December name Claude as co-author. Follow the AI rules of the course, and say it when you are asked.
- MS1, MS2, MS3, MS5 and MS6 belong to their owners. The last audit made small fixes there: `git show a15edef`.

## 9. More detail

[Code map](../../Backend/water-demand-service/docs/02-CODE-MAP.md) ·
[Seasonal history](../../Backend/water-demand-service/docs/13-SEASONAL-HISTORY.md) ·
[Longer guide](../../Backend/water-demand-service/docs/10-DEFENSE-GUIDE.md)
