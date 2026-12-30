# AquaWise | Checkpoint 2 evidence checklist

Use the December 2026 AWD grid. Record the actual commit and date of each run. An unchecked row needs evidence on the final branch. A running service alone cannot establish the grade.

## Reviewed sources

| Snapshot | Scope |
|---|---|
| b2fde81 | Omar's MS4 base. The installer verifies that Backend/water-demand-service is unchanged. |
| cc26951 | main including the MS1 farm editor and map |
| 9c94dfa | Emna's MS5 branch, including the deletion binding and CI configuration |
| 1799046 | Selected team-local UI and backend snapshots, including MS1/MS2 monitoring, MS3, MS5 supply projections and MS6 overlap handling |

The team snapshot is imported by paths with a source reference. The local integration commit does not represent personal authorship of those files. Its other branches, duplicate gateways, former MS4 and lab model are excluded. For the historical development context use the original branches. Review all generated changes before sharing. MS6 deletion handling and Angular weekly controls are new local compatibility changes to review with their owners. No remote change is made.

## Individual · 9 points

| Item | Evidence to collect |
|---|---|
| [ ] MS4 · 1 | Run build and test. Show MS4's own MySQL schema in Backend/docker-compose.yml. Show POST 201, GET 200, PUT 200, revisions and DELETE 204 then 404. Explain ETc = ET0 × Kc, m³ = mm × m² / 1000, gross = crop use / efficiency. Rain is separate. |
| [ ] OpenAPI · 1 | Open http://localhost:18080/ms4/swagger-ui/index.html and expand a real operation. Check schemas, responses and bearer security. |
| [ ] Git · 1 | Show your original regular contributions, including the relevant renames. Run git log --oneline -- Backend/water-demand-service and git log --first-parent --oneline -6 separately. |
| [ ] Explanation and change · 4 | Personally trace a request and practise a small permitted change on a separate practice branch. Rebuild and show the test before and after it. |
| [ ] Added value · 2 | Demonstrate your own outbox retry, revision history and automated cross-service checks. Ask whether they qualify under Other. MS5 CI belongs to MS5. No personal cloud deployment, CI run or monitoring stack is claimed. |

## Team · 11 points

| Item | Evidence to collect |
|---|---|
| [ ] Spring Cloud · 2 | Open http://localhost:8761 and check UP instances. In Backend/api-gateway/src/main/resources/application.properties show lb://ms4-water-demand and StripPrefix. In Frontend/nginx.conf show /api/ to gateway. Check at least one browser request in DevTools. |
| [ ] Keycloak · 1.5 | Show the realm and client names in Documentation/aquawise-realm.json without credentials. Show successful login, anonymous 401, viewer 403, other farmer 403. |
| [ ] Communication · 3 | Trace MS4 Feign calls to MS3, MS1 and MS2. Repeat an outage in this isolated stack and restore it. Show RabbitMQ bindings and actual projections for 7 days, 3 days, deletion. Show that applied irrigation survives. |
| [ ] Docker · 2 | Show check.cmd status, Compose dependencies, network, configuration and separate database volumes. Rehearse startup on the presentation PC. |
| [ ] Shared service · 1.5 | Show LEAF-SCREENING in Eureka, Gateway /leaf/health with token and denied anonymous access, then send a real photo via Angular through MS6 to Python. Explain colour thresholds and uncertainty. No disease diagnosis. Confirm that the use case meets the instructor's expectations. |
| [ ] Front end · 1 | Sign in through Keycloak. Use My Farm, Season & Supply, Water Planner and Irrigation Journal with the same plot. Compare values with the API. Open every menu item and inspect the Network tab for errors. |

## Where to look

* Frontend/src/app/features/season.ts and season.html implement the weekly editor. live.html links to it. core/login.ts supplies the bearer token.
* Under Backend/water-demand-service/src/main/java/tn/aquawise/waterdemand, start with controller/WeeklyPlanController.java, service/WeeklyPlanService.java, client/FeignWeeklyPlanProvider.java, calculator/WaterDemandCalculator.java, repository/WeeklyPlanStore.java and messaging/publisher/PlanOutbox.java.
* Backend/water-budget-service/src/main/java/tn/aquawise/waterbudget/IrrigationInbox.java and Backend/irrigation-journal-service/src/main/java/tn/aquawise/journal/JournalMessaging.java consume the events.
* Backend/leaf-screening/app/main.py measures pixels. Backend/leaf-screening/app/registry.py handles Eureka. The team's separate MobileNetV2 trial reported 15 correct, 12 wrong and 59 uncertain on 86 images. Review Backend/leaf-screening/RESULTS.md on team-local before any model upgrade.

## Run from the new worktree root

Use validation/ms4/check.cmd with build, start, status, test, restore or bundle, one at a time. The test creates QA data on the isolated stack and deletes only its own plan. It uses the network and the shared realm file. Do not share tokens. If the test fails, keep the first failing step and inspect the relevant logs. The local script does not exercise every page, click the Keycloak browser login or rate a student. No full-stack result is recorded until the run succeeds.
