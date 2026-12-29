# 04 · Integration package — MS1 Farm & Plot (Yesmine) ↔ MS4 Water Demand (Omar)

Status words: **VERIFIED IN CODE** = both sides read at commit 29bcdae · **TESTED WITH MOCK** = MS4 test against a fake
MS1 HTTP server · **LIVE** = run against the real MS1 (not done yet) · **PROPOSED** = needs your agreement.

| Direction | What | Status |
|---|---|---|
| MS4 → MS1 | `GET /api/v1/plots/{plotId}` (weekly plan, season estimate) | VERIFIED IN CODE, TESTED WITH MOCK |
| MS4 → MS1 | `GET /internal/plots/{plotId}/access` (one-day plan) | VERIFIED IN CODE, TESTED WITH MOCK |
| MS1 → MS4 | nothing: MS1 does not call MS4 and does not read MS4 events | — |
| Archived plots | Should MS4 refuse a plot with `archived: true`? | PROPOSED (team decision) |

Example values: see [09-TEAM-SCENARIO.md](09-TEAM-SCENARIO.md) (farm `9e2b…0003`, plot `c41d…0007`).

## 1. What MS4 needs from MS1

MS4 calls MS1 with OpenFeign by the Eureka name **`ms1-farm-plot`** (class `client/ms1/FarmPlotClient.java`), inside
the Docker network, **not through the Gateway**. It forwards the user's `Authorization: Bearer <token>` header unchanged.
Timeouts: connect 2 s, read 5 s (shared Config Server value; 4 s when MS4 runs without the Config Server).

### 1.1 `GET /api/v1/plots/{plotId}`

Request: `GET http://ms1-farm-plot/api/v1/plots/c41d0000-0000-4000-8000-000000000007`, header `Authorization: Bearer …`.

Answer 200 (your `PlotResponse`, unchanged):

```json
{
  "id": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "name": "North plot",
  "areaM2": 5000,
  "latitude": 35.68,
  "longitude": 10.10,
  "locationSource": "PLOT",
  "irrigationMethod": "DRIP",
  "efficiencyFraction": 0.90,
  "efficiencyKind": "DECLARED",
  "flowLps": 1.5,
  "archived": false,
  "demoData": false
}
```

| Field | Type | Unit | MS4 uses it? | Rule checked by MS4 → MS4 answer (422) when broken |
|---|---|---|---|---|
| `id` | UUID string | — | yes | equals the requested `plotId` (= the `plotId` given by MS3) → `FARM_INVALID_DATA` |
| `farmId` | UUID string | — | yes | equals the `farmId` given by MS3 → `FARM_INVALID_DATA` |
| `areaM2` | decimal | m² | yes | present → `PLOT_DATA_MISSING`; > 0 → `INVALID_PROVIDER_DATA` |
| `latitude` / `longitude` | decimal | degrees | yes | present → `PLOT_DATA_MISSING`; −90…90 / −180…180 → `INVALID_PROVIDER_DATA` |
| `efficiencyFraction` | decimal or `null` | fraction 0–1 | yes | 0 < e ≤ 1 → `INVALID_PROVIDER_DATA`; `null` → no gross volume (`grossKind: UNKNOWN`) |
| `efficiencyKind` | `DECLARED` / `UNKNOWN` | — | yes | `DECLARED` ⇔ `efficiencyFraction` not null → `FARM_INVALID_DATA` |
| `demoData` | boolean | — | yes | copied to the plan |
| `name`, `locationSource`, `irrigationMethod`, `flowLps`, `archived` | — | — | no (ignored) | — |

### 1.2 `GET /internal/plots/{plotId}/access`

Answer 200 (your `PlotAccessResponse`, unchanged):

```json
{
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "ownerSub": "<sub of the token>",
  "allowed": true,
  "areaM2": 5000,
  "latitude": 35.68,
  "longitude": 10.10,
  "locationSource": "PLOT",
  "archived": false
}
```

MS4 needs `allowed: true`, `plotId` equal to the requested id, `areaM2` > 0. If `latitude`/`longitude` are null and
the farmer did not type ET0, MS4 answers 409 (it cannot ask MS2 for the weather).

### 1.3 Status codes MS4 expects from MS1

| MS1 answers | Meaning | MS4 weekly answer | MS4 one-day / season answer |
|---|---|---|---|
| 200 | OK | continues | continues |
| 401 | token missing/invalid/wrong audience | 401 `FARM_UNAUTHORIZED` | 401 |
| 403 | plot of another farmer | 403 `FARM_NOT_OWNED` | 403 |
| 404 | unknown plot | 404 `FARM_NOT_FOUND` | 404 |
| 5xx, timeout, MS1 down | — | 503 `FARM_SERVICE_UNAVAILABLE` | 503 |

MS4 never saves a plan after one of these errors.

## 2. What MS4 provides to MS1

Nothing. MS1 has no dependency on MS4.

## 3. Already implemented

| Side | What | Where |
|---|---|---|
| MS1 | both endpoints, owner check by token `sub`, 401/403/404, `efficiencyKind` rule | `PlotController`, `InternalAccessController`, `PlotService`, `InternalAccessService` |
| MS1 | role `farmer` required on both endpoints, audience `ms1-farm-plot` required | `ApiSecurity`, `application.properties` |
| MS4 | Feign client, error mapping, field checks above | `client/ms1/FarmPlotClient.java`, `client/FeignWeeklyPlanProvider.java` |
| MS4 | tests with a fake MS1 (200, 401, 403, 404, 500, timeout, wrong ids) | `integration/FeignWeeklyPlanHttpTest` |

Authentication: the Keycloak clients `aquawise-angular` and `aquawise-postman` already add the audience
`ms1-farm-plot` (`Documentation/aquawise-realm.json`), so the user token forwarded by MS4 is accepted by MS1.

## 4. Missing or incompatible

- **Nothing is incompatible** in the code.
- Not tested live: no run of MS4 against the real MS1 yet (Docker not available on the MS4 computer).
- Open question: MS4 does not check `archived`. A plan can be made for an archived plot.

## 5. What you (Yesmine) need to do

1. **Nothing to implement.** Please do not rename the fields above, keep UUIDs, and keep `efficiencyKind` consistent.
2. Tell me your choice for archived plots: (a) MS4 accepts them (today), or (b) MS4 refuses them with
   409 `PLOT_ARCHIVED`. If (b), I add the check in MS4; MS1 changes nothing.
3. Run the test below once the stack is up and tell me the result.

## 6. Test commands (PowerShell, stack started, tokens from [09](09-TEAM-SCENARIO.md))

```powershell
$H = @{ Authorization = "Bearer $FARMER" }
$plot = Invoke-RestMethod "http://localhost:18080/ms1/api/v1/plots/$PLOT" -Headers $H
$plot | Select-Object id, farmId, areaM2, latitude, longitude, efficiencyFraction, efficiencyKind
# The internal endpoint is not reachable through the Gateway: call it inside the Docker network
docker compose -f Backend/docker-compose.yml exec ms1 wget -qO- --header "Authorization: Bearer $FARMER" "http://127.0.0.1:8081/internal/plots/$PLOT/access"
# Same call with the other farmer → 403
docker compose -f Backend/docker-compose.yml exec ms1 wget -qO- --header "Authorization: Bearer $FARMER2" "http://127.0.0.1:8081/internal/plots/$PLOT/access"
```

Expected: the plot JSON with `efficiencyKind: DECLARED`; the access JSON with `allowed: true`; then
`wget: server returned error: HTTP/1.1 403`.

## 7. Acceptance checklist

- [ ] `GET /api/v1/plots/{id}` returns the 13 fields above, UUIDs as strings.
- [ ] `efficiencyKind` = `DECLARED` when `efficiencyFraction` is set, `UNKNOWN` when it is null.
- [ ] 403 for another farmer's plot, 404 for an unknown plot, 401 without token.
- [ ] `/internal/plots/{id}/access` returns `allowed: true` for the owner.
- [ ] Step 4 of [09-TEAM-SCENARIO.md](09-TEAM-SCENARIO.md) returns 201 (MS4 used your plot).
- [ ] Decision on archived plots sent to Omar.

## 8. Message for Yesmine

> Hi Yesmine! MS4 (water demand) calls two MS1 endpoints with OpenFeign by the name `ms1-farm-plot`, forwarding the
> farmer's token: `GET /api/v1/plots/{plotId}` and `GET /internal/plots/{plotId}/access`. I checked your
> `PlotResponse` and `PlotAccessResponse`: they match, so **you have nothing to implement**. Please just keep the field
> names, the UUIDs, and the rule "efficiencyKind = DECLARED only when efficiencyFraction is set".
> One question: should MS4 refuse an archived plot (409 PLOT_ARCHIVED), or accept it as today?
> The full package with JSON and test commands is in `Backend/water-demand-service/docs/04-MS1-CONTRACT.md`. Thanks!
