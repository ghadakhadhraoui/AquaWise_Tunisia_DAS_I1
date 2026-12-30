# Test results

30 December 2026, Windows 11, Docker Desktop. Every number comes from a run on that day.

## Automated tests (services around them are replaced)

They use an in-memory database and mocked or small local HTTP servers. They prove the rules, not the whole system.

| Part | Tests | Result |
|---|---:|---|
| MS1 | 61 | passed |
| MS2 | 59 | passed |
| MS3 | 11 | passed |
| **MS4** | **97** | passed |
| MS5 | 20 | passed |
| MS6 | 30 | passed |
| Gateway | 1 | passed |
| Python service, with the real model and real photos | 18 | passed |
| Angular | 45 | passed |

The Java and Angular tests also passed in clean Linux containers, with the commands of `.github/workflows/aquawise-ci.yml`.
The workflow file is valid (`actionlint`). It has not run on GitHub yet.

## Live tests (nothing is replaced)

Real Keycloak tokens, Gateway, Eureka, MySQL, RabbitMQ, Open-Meteo, SoilGrids and ONNX model. Run them with `.\aquawise test`.

| Script | Checks | Result |
|---|---:|---|
| `validation/ms4/scenario.py`: plan, revision, deletion, season, events | 14 | passed |
| `validation/leaf-ai/leaf_scenario.py`: photos, limits, access | 20 | passed |
| `validation/api/api_audit.py`: every service, CRUD, rules, 401, 403, 404, 409 | 37 | passed |
| `.\validation\ms4\check.cmd test no-model`: colours without the model | 3 | passed |

## Real browser (Microsoft Edge, no mocks except where noted)

| Part | Checks | Result |
|---|---:|---|
| Farm, journal, alerts, leaf colours | 18 | passed |
| Seasonal history. Errors 403, 422 and 503 were forced in the browser | 20 | passed |
| Themes, menu, old addresses, access, baseline | 18 | passed |
| Water plans and supply | 15 | passed |
| Leaf Check, 360 to 1920 px. One 503 was forced | 33 | passed |
| Demonstration script | 17 | passed |
| 21 views, light and dark, 390 and 1366 px | 84 images | no sideways overflow, no console error |

These browser scripts need Playwright and are not part of the project.

## Failure tests, on a separate copy with its own databases

The containers were really stopped: RabbitMQ, MS5, MS3, Python, MS1 and MS4. **9 of 9 passed.** The results are in the table
"When something stops" of [COMMUNICATION-FLOWS.md](COMMUNICATION-FLOWS.md).

## Second computer, simulated

An archive of the project was extracted into a folder with a space in its name and started with empty databases and other ports.
14 containers became healthy, the demonstration farm was created, and the live tests above passed. It was the same physical PC.

## Baseline of Omar

Estimate "Historical baseline 2016-2025" of plot 46115fa8: LOW 610.65, TYPICAL 693.36, HIGH 802.89 m³. Identical before and after.

## Not tested

- A second physical computer, and other browsers than Edge.
- Many users at the same time.
- The leaf model on photos from Tunisia.
- The change to the climate period 2017–2026 with real data: possible from 6 January 2027. The rule itself has a unit test.
