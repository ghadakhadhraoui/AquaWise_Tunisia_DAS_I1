# MS4 evaluation guide

The live demo runs Eureka, MS4, Emna’s Gateway, and the existing Angular monitoring dashboard. It uses the default profiles and listens on loopback. Weekly plans and OpenFeign are demonstrated with automated tests.

## Start and stop on Windows

Open PowerShell in the integration repository root. You need JDK 25, Node.js 24 with npm, and Git. Maven and npm need internet access on a fresh machine unless their caches already contain the dependencies. Set the JDK path for this terminal if the script cannot find the installation under `JAVA_HOME`, `.jdks`, or the current Java path.

```powershell
$env:AQUAWISE_JDK25 = 'C:\path\to\jdk-25'
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/evaluation/Start-MS4Demo.ps1 -Prepare
```

`-Prepare` builds Eureka, MS4, and Gateway with the repository Maven wrapper, runs their tests, and installs locked Angular dependencies when needed. Subsequent starts can omit `-Prepare`. The script checks ports 8761, 8084, 8080 and 4200, waits for HTTP responses and Eureka registration, and prints the local log directory. The JDK override applies only to the demo and its build. The Windows wrapper uses a temporary junction into the existing Maven cache.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/evaluation/Stop-MS4Demo.ps1
```

The stop script checks the executable path and start time of each recorded process before stopping it and its child processes. Use it from the same checkout. If a port is already occupied, identify its owner before deciding what to stop.

For VS Code, the tracked task template is `scripts/evaluation/vscode-tasks.json`. Copy it only when `.vscode/tasks.json` does not exist. If a local tasks file already exists, add the three task entries to it. Run a task with **Terminal → Run Task**.

```powershell
if (!(Test-Path .vscode/tasks.json)) {
    New-Item -ItemType Directory -Force .vscode | Out-Null
    Copy-Item scripts/evaluation/vscode-tasks.json .vscode/tasks.json
}
```

## Live walkthrough

```text
Client ── preview ──> Gateway :8080 ── forwards ──> MS4 :8084
                           │                         │
                           └─ looks up ──> Eureka <───┘ registers
                                           :8761
Angular :4200 ── local development proxy ──> MS4 Actuator + Eureka
```

| Open | Show |
|---|---|
| http://127.0.0.1:8761/ | `MS4-WATER-DEMAND` and `API-GATEWAY` are registered and UP. |
| http://127.0.0.1:4200/ | Show the overview and **MS4 Service Inspector**. The MS4 status, app info and metrics come from live endpoints. Other service cards can be offline in this four-component demo. |
| http://127.0.0.1:8084/actuator/health | Direct health reports `UP`. |
| http://127.0.0.1:8084/actuator/metrics | Direct Micrometer metric names. Try `/actuator/metrics/process.uptime`. |
| http://127.0.0.1:8084/swagger-ui.html | Expand **GET /api/v1/water-estimates/preview**, select **Try it out**, and enter the values below. |
| http://127.0.0.1:8084/v3/api-docs | The generated OpenAPI JSON for the active routes. |

```powershell
$p = '/api/v1/water-estimates/preview?et0=6&kc=1.15&areaM2=5000&efficiency=0.9'
curl.exe -i "http://127.0.0.1:8084$p"
curl.exe -i "http://127.0.0.1:8080$p"
curl.exe -i ("http://127.0.0.1:8080$p" -replace 'efficiency=0.9','efficiency=0')
curl.exe -i -X POST http://127.0.0.1:8080/internal/water-estimates/season
curl.exe -i http://127.0.0.1:8080/actuator/metrics
```

Expected statuses are **200, 200, 400, 404, 404**. The successful preview returns approximately `6.9` mm ETc, `34.5` m³ crop use, and `38.33` m³ gross water demand. In the MS4 inspector, refresh and show request metrics after the preview call. The Angular proxy reads service data directly. The separate preview request on port 8080 shows Gateway routing by Eureka service name.

## Weekly and Feign evidence

Stop the live demo first. Run the documented test command from the same checkout.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/evaluation/Start-MS4Demo.ps1 -TestsOnly
```

The MS4 suite contains 38 tests. Weekly persistence uses migrated H2 in MySQL mode. The Feign tests make real HTTP calls to synthetic MS3, MS1 and MS2 servers with an isolated signed JWT. They verify the request order, input validation, one-transaction persistence, ownership and failure behavior. The seven-day case saves 241.5 m³ crop use and approximately 268.33 m³ gross.

### Evaluation verification

- MS4 passed **38 tests**, including 18 weekly persistence tests and 10 Feign HTTP contract tests. The original 9 calculator tests and 1 endpoint health test also passed. Gateway passed its context test and Eureka packaged successfully.
- Eureka’s dashboard returned **200**. It listed MS4 and Gateway as `UP`. An Edge session rendered live MS4 health, application info, CPU, heap, uptime, thread count and request count in Angular.
- Direct Actuator health, metric names, uptime, Swagger UI and OpenAPI returned **200**. The direct and Gateway previews matched byte for byte. Zero efficiency returned **400** through both paths. The checked internal, Actuator and Swagger paths returned **404** through Gateway.
- Startup refused a duplicate run and a busy port. Shutdown released all four demo ports and left a separate test listener running.

### Remaining limits

MySQL runtime and restart persistence, actual teammate-provider calls, and real Keycloak configuration are pending. Weekly routes stay disabled in the default live demo. The preview uses user-supplied inputs and estimates one day. It excludes rainfall adjustment, soil water balance and irrigation scheduling. Seasonal calculations and RabbitMQ are planned.

### Contribution

Omar’s MS4 contribution covers the calculator, validation, preview API, monitoring dashboard, Swagger, weekly persistence and revisions, Feign consumer, tests, and the MS4 Gateway route. Emna supplied the existing Gateway module, MS5 routes, and MS5 load-balancing configuration. The original Gateway module came from her `origin/emna-dridi` branch at `e80a6783d40043c2dcc3fb1fb8799c22057201ae`. The same module was present at branch tip `48e090e` when imported.

### Ten short answers

| Question | Answer |
|---|---|
| What does MS4 do? | It estimates how much water a crop needs. |
| How do you calculate crop water use? | I multiply ET0 by Kc. Then I multiply by the area and divide by 1,000. |
| Why divide by efficiency? | Some water is lost. At 90% efficiency, we need to supply more than the crop uses. |
| What is Eureka? | It keeps a list of services and their addresses. |
| What is Gateway? | It receives a request and sends it to the right service. |
| How do you show Eureka is used? | The Gateway route has a service name. Eureka tells it where MS4 is running. |
| What does Actuator show? | It shows health and metrics, such as uptime. |
| What is Swagger for? | It shows the API and lets me try a request. |
| What happens if a provider is down? | MS4 returns 503 and saves no plan. |
| What did you test with fixtures? | I tested weekly plans in H2 and Feign with local test servers. |

## Reproduce on a second computer

After the local commits are approved and created, transfer the Git bundle described in the checkpoint plan. Clone it into a fresh directory, point `AQUAWISE_JDK25` at that computer’s JDK if needed, and run `-Prepare`. The build recreates JARs and `node_modules` from versioned inputs. Copy the VS Code template locally if you want its tasks. [Git checkpoint and transfer plan](ms4-git-checkpoint.md)
