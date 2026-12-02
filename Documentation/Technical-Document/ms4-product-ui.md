# AquaWise Tunisia product UI

The product UI combines the V2 farmer workspace and the existing evaluation System Monitor in Angular. The product branch starts at evaluation commit `f4a94a8`. The evaluation checkout can continue serving its original frontend on port 4200 while the product UI runs on port 4201.

## Run the complete demo on Windows

Install Git for Windows, JDK 25, and Node.js 24 with npm. Run the commands in Windows PowerShell. You need access to the team repository and, on the first run, access to the Maven and npm package repositories unless the dependencies are already cached. Maven is downloaded and invoked by the repository's Windows wrapper. The default profile uses loopback and requires no database credentials or external application services.

If the repository is new to this computer, clone it from the directory where you want both worktrees.

```powershell
git clone --no-checkout https://github.com/ghadakhadhraoui/AquaWise_Tunisia_DAS_I1.git
Set-Location .\AquaWise_Tunisia_DAS_I1
```

From the existing `AquaWise_Tunisia_DAS_I1` repository, fetch the product branch and create a separate checkout beside it. A detached worktree is sufficient to run a published version and also works if a local branch already has that name. Choose a new destination if the suggested folder is taken.

```powershell
git fetch origin refs/heads/feature/aquawise-product-ui:refs/remotes/origin/feature/aquawise-product-ui
git worktree add --detach ..\AquaWise_Product_UI origin/feature/aquawise-product-ui
Set-Location ..\AquaWise_Product_UI
git log -1 --format='%H %s'
```

Check Node and npm. Set the optional JDK override to your actual installation directory if the launcher cannot discover JDK 25 through `JAVA_HOME`, your user `.jdks` directory or Java on `PATH`. The override belongs to this PowerShell session.

```powershell
node.exe --version
npm.cmd --version
# Replace the path if an explicit JDK override is needed.
$env:AQUAWISE_JDK25 = 'C:\path\to\jdk-25'
& (Join-Path $env:AQUAWISE_JDK25 'bin\javac.exe') -version
```

From the product worktree root, prepare and start the complete stack.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/evaluation/Start-ProductDemo.ps1 -Prepare
```

`-Prepare` runs Maven `verify` for Eureka, all six baseline services and Gateway, then runs `npm ci` and the Angular production build. The launcher serves the product frontend with the Angular development proxy. Omit `-Prepare` on later starts when the source and build dependencies are unchanged. The launcher for the original evaluation only covers Eureka, Gateway, MS4 and the frontend on 4200. For a full product run, leave the product ports free. [Original evaluation startup](ms4-evaluation.md)

| Component | Port |
|---|---:|
| Eureka | 8761 |
| Gateway | 8080 |
| MS1 Farm & Plot | 8081 |
| MS2 Agro-Environment | 8082 |
| MS3 Crop Suitability | 8083 |
| MS4 Water Demand | 8084 |
| MS5 Water Budget | 8085 |
| MS6 Irrigation Journal | 8086 |
| Product Angular frontend | 4201 |

The launcher checks readiness for each component and prints the URLs and log directory. If another process owns a required port, startup exits with the busy port list. This checkout can also serve just Angular when a compatible complete backend stack is already running.

```powershell
Set-Location Frontend
npm.cmd ci
npm.cmd start -- --host 127.0.0.1 --port 4201
```

### Check the running stack

Open the overview and the System Monitor. The six service cards should show Reachable, Actuator UP and Registered. The Eureka console should list `API-GATEWAY` and MS1 through MS6 as UP. [Overview](http://localhost:4201/overview) · [System Monitor](http://localhost:4201/technical/system-monitor) · [Eureka](http://localhost:8761/)

```powershell
$preview = '/api/v1/water-estimates/preview?et0=6&kc=1.15&areaM2=5000&efficiency=0.9'
Invoke-RestMethod ("http://127.0.0.1:8080" + $preview)
Invoke-RestMethod ("http://127.0.0.1:4201" + $preview)
$registry = Invoke-RestMethod 'http://127.0.0.1:8761/eureka/apps' -Headers @{ Accept = 'application/json' }
$registry.applications.application | ForEach-Object {
    [pscustomobject]@{ Service = $_.name; Port = $_.instance.port.'$'; Status = $_.instance.status }
} | Sort-Object Port | Format-Table -AutoSize
```

Both preview calls should show about 6.9 mm/day crop ET, 34.5 m³/day crop water use and 38.33 m³/day gross demand. Open Water Planner → Quick estimate to see the live result in the farmer workspace.

### Stop and inspect logs

From the same product worktree root, run:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/evaluation/Stop-ProductDemo.ps1
```

The product launcher records its own process IDs, executable paths and start times under `%LOCALAPPDATA%\AquaWise\ProductDemo\<worktree-id>`. The stop script checks that identity before terminating each recorded process tree. Per-run logs are in the printed `run-…` folder there. If you started just Angular in a separate foreground terminal, press Ctrl+C in that terminal.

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

In a clean Windows checkout, the portable launcher built the stack and passed 44 Java tests, including the 38 MS4 tests. An isolated run used spare ports to preserve the running evaluation demo. It verified all seven Eureka registrations, health through the Angular proxy, the original landscape asset, and the preview through Gateway and Angular. Startup refused occupied ports and a duplicate run. Shutdown released the nine test ports while the original demo listeners stayed up.

This local build uses sample agricultural inputs. The water estimate excludes rainfall adjustment. The dated weather inputs, budget scenarios and local weekly plans are illustrative. Leaf Check displays the selected image and performs no diagnosis. Hosted proxy configuration, live weekly persistence, real provider calls, MySQL and Keycloak remain outside this UI integration.
