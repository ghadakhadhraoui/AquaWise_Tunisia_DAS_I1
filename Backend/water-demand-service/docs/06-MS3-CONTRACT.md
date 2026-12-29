# 06 · Integration package — MS3 Crop Suitability (Noor) ↔ MS4 Water Demand (Omar)

Status words: **VERIFIED IN CODE** = both sides read at commit 29bcdae · **TESTED WITH MOCK** = MS4 test against a fake
MS3 HTTP server · **LIVE** = run against the real MS3 (not done yet) · **PROPOSED** = needs your agreement.

| Direction | What | Status |
|---|---|---|
| MS4 → MS3 | `GET /internal/plantings/{id}/kc?from&to` (weekly plan, season estimate) | VERIFIED IN CODE, TESTED WITH MOCK |
| MS4 → MS3 | `GET /internal/plantings/{id}` (season estimate) | VERIFIED IN CODE, TESTED WITH MOCK |
| MS3 → MS4 | nothing: MS3 does not call MS4 and does not read MS4 events | — |
| `demoData` in `/kc` | optional flag | PROPOSED (optional) |

Example values: see [09-TEAM-SCENARIO.md](09-TEAM-SCENARIO.md) (planting `7b0c…0012`, TOMATO planted 2027-04-01).

## 1. What MS4 needs from MS3

OpenFeign by the Eureka name **`ms3-crop-suitability`** (`client/ms3/CropSuitabilityClient.java`), inside the Docker
network (not through the Gateway), with the user's `Authorization: Bearer <token>` forwarded. Timeouts: connect 2 s,
read 5 s. **MS4 calls MS3 first**: the planting gives MS4 the `plotId` and `farmId` it then sends to MS1.

The planting identifier is your **`publicId`** (UUID), never the numeric `id`.

### 1.1 `GET /internal/plantings/{id}/kc?from={date}&to={date}`

Example: `GET http://ms3-crop-suitability/internal/plantings/7b0c0000-0000-4000-8000-000000000012/kc?from=2027-07-05&to=2027-07-11`

Answer 200 (your record `InternalPlantingController.DailyKc`, unchanged; 2 of the 7 days shown):

```json
{
  "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "cropCode": "TOMATO",
  "profileVersion": 1,
  "source": "FAO-56 Table 11 and FAO-56 Table 12",
  "days": [
    { "date": "2027-07-05", "dayIndex": 96, "stage": "MID", "kc": 1.15 },
    { "date": "2027-07-06", "dayIndex": 97, "stage": "MID", "kc": 1.15 }
  ]
}
```

| Field | Type | Rule checked by MS4 → MS4 answer (422) when broken |
|---|---|---|
| `plantingId` | UUID string | canonical UUID, equal to the requested id → `CROP_INVALID_DATA` |
| `plotId`, `farmId` | UUID string | canonical UUID, not null → `CROP_INVALID_DATA` / `PLANTING_DATA_MISSING` |
| `cropCode` | text ≤ 100 | not blank → `PLANTING_DATA_MISSING` |
| `profileVersion` | integer ≥ 1 | → `PLANTING_DATA_MISSING` (saved as `cropProfileVersion`) |
| `source` | text | not blank → `CROP_INVALID_DATA` |
| `days[].date` | ISO date | inside `from..to`, no duplicate → `CROP_INVALID_DATA` |
| `days[].stage` | text | not blank → `CROP_INVALID_DATA` |
| `days[].kc` | decimal ≥ 0, no unit | one per requested day; missing → **`KC_MISSING`** |
| `days[].dayIndex` | integer | not used |
| `demoData` | boolean, optional | absent = `false` |

### 1.2 `GET /internal/plantings/{id}`

Answer 200 (your record `Season`):

```json
{
  "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "cropCode": "TOMATO",
  "status": "ACTIVE",
  "firstDay": "2027-04-01",
  "lastDay": "2027-08-23"
}
```

MS4 uses `firstDay`/`lastDay` to cut the months asked by MS5 to the real season (TOMATO = 30 + 40 + 45 + 30 = 145 days).

### 1.3 Status codes MS4 expects from MS3

| MS3 answers | Meaning | MS4 weekly | MS4 season |
|---|---|---|---|
| 200 | OK | continues | continues |
| 400 | `from` > `to` or more than 400 days (MS4 never asks this) | 503 `CROP_SERVICE_UNAVAILABLE` | 503 |
| 401 | token missing/invalid | 401 `CROP_UNAUTHORIZED` | 401 |
| 403 | planting of another farmer | 403 `CROP_NOT_OWNED` | 403 |
| 404 | unknown planting | 404 `CROP_NOT_FOUND` | 404 |
| 422 | `PLANTING_CLOSED`, `DATE_OUTSIDE_SEASON`, `KC_PROFILE_MISSING` | 422 `CROP_INVALID_DATA` | 422 |
| 5xx, timeout, down | — | 503 `CROP_SERVICE_UNAVAILABLE` | 503 |

When MS3 fails, MS4 does not call MS1 or MS2 and saves nothing.

## 2. What MS4 provides to MS3

Nothing. MS3 has no dependency on MS4.

## 3. Already implemented

| Side | What | Where |
|---|---|---|
| MS3 | both internal endpoints, owner check by token `sub`, 404/403/422 codes | `InternalPlantingController`, `CropController.owned` |
| MS3 | daily Kc from FAO-56 stages (straight line in DEVELOPMENT and LATE) | `CropSeason`, `CropSeed` (TOMATO, BELL_PEPPER) |
| MS3 | token forwarded to MS1 when a planting is created | `CropController.forwardAuthorization` |
| MS4 | Feign client, UUID checks, one Kc per day, error mapping, "MS3 first" order | `client/ms3/CropSuitabilityClient.java`, `client/FeignWeeklyPlanProvider.java`, `service/WeeklyPlanService.java` |
| MS4 | tests with a fake MS3 (good answer, missing Kc, numeric id, 403, 404, 422, 500) | `integration/FeignWeeklyPlanHttpTest`, `integration/WeeklyPlanIntegrationTest` |

## 4. Missing or incompatible

- **Nothing is incompatible** in the code.
- The answer of `POST /api/v1/plantings` contains both `id` (number) and `publicId` (UUID). Clients must use
  `publicId`. This works, but it is easy to confuse in the front end and in tests.
- Not tested live yet (no Docker on the MS4 computer).
- MS3 `/internal/**` accepts any valid token (no `farmer` role check). The Gateway closes `/internal/**` and MS4 checks
  the role itself, so this is safe; the shared standard recommends `hasRole("farmer")` for consistency (optional).

## 5. What you (Noor) need to do

1. **Nothing to implement.** Please keep: UUIDs as text, one Kc per requested day, the 422 reasons, and the order
   "planting not found → 404, other owner → 403".
2. Optional: add `"demoData": true` to the `/kc` answer when a crop profile is a demonstration fixture.
3. Run the test below once the stack is up and tell me the result.

## 6. Test commands (PowerShell, stack started, `$FARMER`, `$FARMER2` and `$PLANTING` from [09](09-TEAM-SCENARIO.md))

```powershell
$from = (Get-Date).AddDays(1).ToString('yyyy-MM-dd'); $to = (Get-Date).AddDays(7).ToString('yyyy-MM-dd')
docker compose -f Backend/docker-compose.yml exec ms3 wget -qO- --header "Authorization: Bearer $FARMER" "http://127.0.0.1:8083/internal/plantings/$PLANTING/kc?from=$from&to=$to"
docker compose -f Backend/docker-compose.yml exec ms3 wget -qO- --header "Authorization: Bearer $FARMER" "http://127.0.0.1:8083/internal/plantings/$PLANTING"
# Other farmer → 403 ; date after the season → 422
docker compose -f Backend/docker-compose.yml exec ms3 wget -qO- --header "Authorization: Bearer $FARMER2" "http://127.0.0.1:8083/internal/plantings/$PLANTING"
docker compose -f Backend/docker-compose.yml exec ms3 wget -qO- --header "Authorization: Bearer $FARMER" "http://127.0.0.1:8083/internal/plantings/$PLANTING/kc?from=2030-01-01&to=2030-01-02"
```

Expected: 7 days with `stage: MID` and `kc: 1.15` (planting made 94 days ago); the season with `status: ACTIVE`;
then `HTTP/1.1 403`; then `HTTP/1.1 422`.

## 7. Acceptance checklist

- [ ] `/kc` returns exactly one day per requested date, with `stage` and `kc`.
- [ ] `plantingId`, `plotId`, `farmId` are UUID strings (`publicId`, not the numeric `id`).
- [ ] 403 for another farmer, 404 for an unknown planting, 422 with `DATE_OUTSIDE_SEASON` after the season.
- [ ] `/internal/plantings/{id}` returns `firstDay` and `lastDay`.
- [ ] Step 4 of [09-TEAM-SCENARIO.md](09-TEAM-SCENARIO.md) returns 201 with `days[].kc` = your Kc.

## 8. Message for Noor

> Hi Noor! MS4 (water demand) calls MS3 with OpenFeign by the name `ms3-crop-suitability`, forwarding the farmer's
> token: `GET /internal/plantings/{id}/kc?from&to` (one Kc per day) and `GET /internal/plantings/{id}` (season dates).
> `{id}` is the planting `publicId`. I checked `InternalPlantingController`: the fields match, so **you have nothing to
> implement**. Please keep UUIDs as text, one Kc per day, and the 422 reasons (PLANTING_CLOSED, DATE_OUTSIDE_SEASON,
> KC_PROFILE_MISSING). Optional: add `demoData` to the /kc answer. Full package:
> `Backend/water-demand-service/docs/06-MS3-CONTRACT.md`. Thanks!
