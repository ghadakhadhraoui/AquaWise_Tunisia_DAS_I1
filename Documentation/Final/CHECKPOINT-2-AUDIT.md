# Checkpoint 2: audit of the 11 criteria

Checked on 30 December 2026 on the branch `feature/omar-aquawise-final`. The criteria are those given by Omar; the official PDF was
not available during the audit. **This page shows evidence. It does not predict a grade.**

State: ✔ works and was tested · ◐ works, with a limit written below.

## Individual, 9 points (MS4)

| # | Criterion | State | Evidence | Show it |
|---|---|---|---|---|
| 1 | Service, code and API (1) | ✔ | Own database `water_estimate_db`, Eureka name, Gateway route, create, read, update, delete, revisions; layers controller, service, calculator, repository, client; 400, 401, 403, 404, 409, 422, 503 | `.\aquawise test`; [guide, section 3](MS4-DEFENSE-GUIDE.md#3-where-is-) |
| 2 | Documentation through the Gateway (1) | ✔ | 13 operations with summary, schema, answers and bearer security. The five other services also open, with success answers and refusals | <http://localhost:18080/ms4/swagger-ui/index.html>, **Authorize** |
| 3 | Git contributions (1) | ◐ | Commits from 25 November to 30 December 2026, several branches. Limit: many commits are of the last two days, and those of 30 December name Claude as co-author | [guide, section 8](MS4-DEFENSE-GUIDE.md#8-contributions-in-git) |
| 4 | Questions and live change (4) | prepared | 17 questions, 5 changes that were really tried | [guide, sections 6 and 7](MS4-DEFENSE-GUIDE.md#6-questions-of-a-professor) |
| 5 | Added value (2) | ✔ | Seasonal history and comparison, revision history, outbox, Prometheus and Grafana for MS4 and MS5, live API checks. ◐ CI: the workflow for the whole project was run command by command on Linux, but never on GitHub, because the branch is not pushed | `.\aquawise monitoring`, [outbox demonstration](DEMO-SCENARIO.md#rabbitmq-stops-no-plan-is-lost-2-minutes) |

## Team, 11 points

| # | Criterion | State | Evidence | Show it |
|---|---|---|---|---|
| 6 | Spring Cloud (2) | ✔ | Eight applications UP in Eureka, `lb://` routes, Config Server read by the six services in Docker | <http://localhost:8761>, `Backend/config-server/src/main/resources/shared` |
| 7 | Keycloak (1.5) | ✔ | Realm `aquawise`, clients `aquawise-angular` and `aquawise-postman`, roles `farmer` and `viewer`. 401 without a token and 403 for `viewer` on all seven routes. The realm is imported at the first start | `Documentation/aquawise-realm.json` |
| 8 | Communication (3) | ✔ | OpenFeign by Eureka name in five services, errors turned into 503, five RabbitMQ events with three queues, outage tests | [COMMUNICATION-FLOWS.md](COMMUNICATION-FLOWS.md) |
| 9 | Docker and Compose (2) | ✔ | One command, 14 containers, one network, volumes, variables, `depends_on` with health checks | `Backend/docker-compose.yml`, `.\aquawise status` |
| 10 | Shared advanced service (1.5) | ◐ | Python and FastAPI, in Eureka, called by MS6 and shown in the site, `GET /leaf/health` through the Gateway. Limits: no database of its own (MS6 keeps the results), and the experimental model did not pass our field test | Leaf Check, [RESULTS.md](../../Backend/leaf-screening/RESULTS.md) |
| 11 | Frontend and demonstration (1) | ✔ | Login with Keycloak, every call through the Gateway, one story across the six services | [DEMO-SCENARIO.md](DEMO-SCENARIO.md) |

## Found and fixed during this audit

| Problem | Fix |
|---|---|
| After a new build, the site could answer 502: Nginx kept the old address of the Gateway | Nginx asks Docker for the address every 10 seconds. Checked by giving the Gateway a new address |
| "Ready" was announced some seconds before the Gateway knew every service | `aquawise start` waits until all of them answer through the site |
| Old local build output was sent into the Java images | Left out in `.dockerignore` |
| From 1 January 2027, a December that is not complete could be saved in the climate of a whole year | MS2 changes the period on 6 January, and only when the last year is complete |
| MS6 accepted applied water for a future day | 400, and the button is off for a future day |
| Any farmer could add values to the shared FAO-56 crops | 403 for these crops |
| A weather condition saved while the page was loading could announce "no alert" | The page waits for the newest lists. A test reproduces the old error |
| "Check on my plot" showed no check when the plot already had a crop | The check is shown, without the button to plant |
| Leaf Check was wider than the screen before a photo was chosen | The hidden file field stays in its zone |
| Swagger of MS1 showed closed addresses; MS1, MS2, MS3, MS5 had missing summaries or answers | Completed |
| Monitoring looked for MS5 at an address that Docker does not publish | Prometheus reads MS4 and MS5 inside the Docker network |
| CI tested only MS5 | `aquawise-ci.yml` tests Java, Python, Angular and Docker |

## Still open

1. **Is a Python service without its own database accepted?** The course slides show a shared service with MongoDB or PostgreSQL.
   Ask the professor.
2. **Teammates** should read the small changes in their services (`git show a15edef`) before anything is merged into `main`.
3. The course slides also ask for a **project management tool**. The repository contains only [TEAM-PLAN.md](../TEAM-PLAN.md).
4. The CI workflow has to be seen green on GitHub after the push.
