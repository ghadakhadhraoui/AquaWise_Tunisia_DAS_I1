# Microservices Observability Dashboard (development)

Angular page at http://localhost:4200/ that shows the live state of the six AquaWise services, the Eureka registry and a detailed inspector for MS4 (Water Demand Estimates).

It is a **developer and demonstration tool**, not the farmer-facing application. All values come from real HTTP responses; nothing is simulated.

## What it reads

| Signal | Request from Angular | Forwarded by the dev proxy to | Meaning |
| --- | --- | --- | --- |
| HTTP reachability | `GET /api/msN/hello` | `127.0.0.1:808N/hello` | The process answers on its port (200 `text/plain`). |
| Actuator health | `GET /api/msN/actuator/health` | `127.0.0.1:808N/actuator/health` | Spring Boot's self-assessment (`UP`, `DOWN`…). |
| Eureka registration | `GET /api/eureka/apps` (`Accept: application/json`) | `127.0.0.1:8761/eureka/apps` | The service is in the registry and renews its lease. |
| MS4 info | `GET /api/ms4/actuator/info` | `127.0.0.1:8084/actuator/info` | `info.app.*` properties (name, version, method…). |
| MS4 metrics | `GET /api/ms4/actuator/metrics[/{name}[?tag=k:v]]` | `127.0.0.1:8084/actuator/metrics…` | Micrometer metrics. |

The three signals are independent. A service can answer `/hello` while not yet registered, or remain in the registry for up to ~90 s after it stops (lease expiry and the registry's response cache).

## MS4 metrics and how they are computed

| Display | Source | Processing |
| --- | --- | --- |
| Process CPU | `process.cpu.usage` | Fraction of all cores × 100 → % |
| Heap used / max | `jvm.memory.used` and `jvm.memory.max` with `tag=area:heap` | Bytes → KiB/MiB/GiB. Heap only, because summing all pools mixes undefined (-1) maxima. |
| Uptime | `process.uptime` | Seconds → "h min s" |
| Live threads | `jvm.threads.live` | As reported |
| HTTP requests | `http.server.requests` | `COUNT`, mean = `TOTAL_TIME / COUNT`, `MAX` (recent window). Includes the dashboard's own polling. |
| Request rate chart | two consecutive `COUNT` samples | (ΔCOUNT) / (Δtime). No value for the first sample, after a gap or after a restart. |
| Preview API calls | `http.server.requests?tag=uri:/api/v1/water-estimates/preview` | Requested only once MS4 lists that URI, i.e. after at least one real call. |

Charts keep the last 120 samples in memory (10 minutes at 5 s). History starts when the page opens and is lost on reload. A failed poll is stored as a gap (red tick), never as zero. A metric missing from `/actuator/metrics` is shown as "Not exposed".

## Failure behaviour

- Each endpoint keeps its **latest attempt** and its **last success** separately. If the latest attempt fails, the old value is still shown but labelled **STALE** with its time and the failure reason.
- When Eureka is unreachable, registration is reported as **unknown**, never as "not registered".
- Timeouts: 3 s for `/hello` (as before), 4 s for Actuator and Eureka. Polls never overlap: the next poll is scheduled only after the previous one finishes. Timers and in-flight requests are cancelled when the components are destroyed.
- The proxy answers HTTP 500 with an empty body when a service is not listening; the dashboard reports this as "Service not reachable".
- An HTML answer to a JSON request means the proxy route is missing (Angular served `index.html`). The dashboard reports it instead of treating it as success.

## Security scope

- The proxy exists only while `ng serve` runs. **It is a temporary development measure; the final application must call the team API Gateway.**
- Only the exact paths listed above are proxied. No other Actuator endpoint and no Eureka write operation is reachable through it.
- No CORS rule was added to any service, and no service configuration was changed. Actuator must not be exposed publicly in deployment.

## Running and demonstrating

1. Start Eureka, then the services you want to show (see the main README).
2. `cd Frontend`, then `npm start`. **Restart `ng serve` after any change to `proxy.conf.json`**; it is read only at start-up.
3. Open http://localhost:4200/.
4. Suggested demonstration:
   - Overview: compare "HTTP reachable", "Actuator health UP" and "Registered in Eureka".
   - Architecture: select MS4 to see its live Eureka instance (lease, last renewal).
   - MS4 Inspector: show health groups and the info read from `/actuator/info`; switch to **Raw JSON view** to show the real responses and their `application/vnd.spring-boot.actuator.v3+json` content type.
   - Stop MS4 (Ctrl+C): within one poll its card turns Unreachable, the inspector marks values STALE and the charts show gaps. Eureka keeps it registered until the lease expires. Restart it to show recovery.

## Code map (`Frontend/src/app`)

| Path | Role |
| --- | --- |
| `monitoring/services.config.ts` | The six services, ports, URLs, timeouts, polling options |
| `monitoring/http-client.ts` | `fetch` with timeout, content-type checks, failure classification, stale-state helpers |
| `monitoring/poller.ts` | Non-overlapping polling loop |
| `monitoring/system-monitor.store.ts` | Hello, health and Eureka state (signals) |
| `monitoring/eureka-registry.ts` | Registry parsing and registration status |
| `monitoring/dashboard/`, `service-card/`, `architecture-diagram/`, `line-chart/`, `json-viewer/` | Presentation components |
| `ms4-monitor/` | MS4 inspector: store, metric definitions and derivations, metrics panel, metric catalogue |
