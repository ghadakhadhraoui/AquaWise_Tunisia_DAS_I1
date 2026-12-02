# AquaWise Tunisia product UI

The product UI combines the V2 farmer workspace and the existing evaluation System Monitor in Angular. The product branch starts at evaluation commit `f4a94a8`. The evaluation checkout can continue serving its original frontend on port 4200 while the product UI runs on port 4201.

## Local startup

Use Node.js 24 and PowerShell. Start the backend from the frozen evaluation checkout using its evaluation scripts if it is down. The product UI uses the running Gateway on 8080, Eureka on 8761 and, for monitoring, the existing service endpoints on 8081–8086. The four-component demo is sufficient for the live estimate. The monitor reports the status of each service it can reach. [Evaluation startup and shutdown](ms4-evaluation.md)

From the root of the product worktree, run:

```powershell
Set-Location Frontend
npm.cmd ci
npm.cmd start -- --host 127.0.0.1 --port 4201
```

Open the farmer overview and the System Monitor. Press Ctrl+C in the PowerShell window running the product frontend to stop it. The frozen evaluation checkout manages its own processes. [Overview](http://localhost:4201/overview) · [System Monitor](http://localhost:4201/technical/system-monitor)

## Reference and Angular structure

The supplied V2 `HANDOFF.md`, `dist/index.html`, `dist/style.css`, `dist/app.js`, `dist/model.js`, and `dist/features/` defined the farmer layout, styles, sample records and interactions. The four SVG originals under `Frontend/public/assets/v2/` preserve the mark, light and dark logos, and landscape. The shell renders the original mark alongside the wordmark text, following the reference navigation. The scoped `product.css` carries the V2 forest, sage and water palette, Georgia display headings, and the Inter body font stack. It shares those colors with the monitor while preserving the monitor's own component styles.

Angular Router and the standalone `layout/workspace-shell` provide navigation and shared farm and plot selection. The standalone screens under `features/` use Angular templates and signals. The `shared/` components provide cards, headings, charts, empty states, icons and a native dialog with reactive forms. The typed sample model and local store under `core/` hold demonstration records. The independent `core/water-api.ts` service handles the live preview.

| Page | Route | Source |
|---|---|---|
| Welcome and first-time onboarding | `/welcome` | Browser-local demonstration entry and setup |
| Overview | `/overview`, default | Example daily and weekly estimates, allocation and journal |
| My Farm | `/my-farm` | Local farms, plots and selection |
| Weather & Soil | `/weather-soil` | Illustrative environment data |
| Crop Advisor | `/crop-advisor` | Sample crop assessments, comparisons and planting |
| Water Planner | `/water-planner` | Live MS4 quick estimate by default. Explicit offline estimates and weekly plans are local |
| Water Budget | `/water-budget` | Local allocation, sources, recorded use and scenarios |
| Irrigation Journal | `/irrigation-journal` | Local irrigation records and volume conversions |
| Leaf Check | `/leaf-check` | Image preview in the browser |
| Notifications | `/notifications` | Events inferred from local demonstration records |
| Settings | `/settings` | Local display name, default farm, units and reminders |
| System Monitor | `/technical/system-monitor` | Live Eureka, reachability, Actuator and MS4 runtime measurements |

Demo records use the `aquawise-v2-angular-demo` local-storage entry. Recorded irrigation changes the selected farm's allocation balance. A saved weekly plan retains the daily inputs and volumes it contained at save time. First-time setup clears the demo records after confirmation. Settings can restore the sample.

## Live estimate and monitoring

The Water Planner sends a typed `GET /api/v1/water-estimates/preview` request. The Angular development proxy forwards that exact path and query to Gateway on port 8080. Gateway resolves MS4 through Eureka and forwards to port 8084. The page shows the backend's `etcMm`, `cropUseM3` and `grossM3`, and labels the agricultural inputs as demonstration or manual values. The UI converts 90% to `efficiency=0.9`. Missing efficiency prevents a live request. A failed request shows an error. The explicitly selected offline mode can show crop use with gross demand unavailable when efficiency is unknown.

The technical route mounts the existing `monitoring/` and `ms4-monitor/` implementation. It reuses the original stores, polling, architecture diagram, service cards, MS4 charts and Visual and Raw JSON views. The existing Angular monitoring proxy contacts Eureka and the services directly. Monitoring traffic can be inspected independently of the calculation through Gateway. The route hosts the existing dashboard once and stops its polling when the user leaves it.

## Verification and limits

Angular's production build and TypeScript no-emit check passed. The MS4 regression suite passed 38 tests with zero failures. The live preview through port 4201 returned HTTP 200 with approximately 6.9 mm/day crop ET, 34.5 m³/day crop water use and 38.33 m³/day gross demand for ET₀ 6, Kc 1.15, 5,000 m² and 90% efficiency.

In Edge, all 11 farmer pages rendered at 390 px and 1,024 px without page-wide horizontal overflow. Browser checks covered empty onboarding, farm and plot edits and selection, crop comparison and planting, weekly plans, journal volume conversion, allocation updates, image preview, notifications and settings. Browser network traces confirmed the preview query. Invalid inputs and missing efficiency blocked the live request. An isolated browser HTTP 503 exercised the unavailable message while the actual Gateway kept running, and choosing offline mode produced a separately labelled result.

The six service cards showed reachability and Eureka registration. Eureka showed all six services and Gateway as `UP`. Browser checks also exercised the architecture anchor, live MS4 application information and metrics, Visual and Raw JSON views, manual refresh, interval changes, pause, route teardown and the mobile monitor.

This local build uses sample agricultural inputs. The water estimate excludes rainfall adjustment. The dated weather inputs, budget scenarios and local weekly plans are illustrative. Leaf Check displays the selected image and performs no diagnosis. Hosted proxy configuration, live weekly persistence, real provider calls, MySQL and Keycloak remain outside this UI integration.
