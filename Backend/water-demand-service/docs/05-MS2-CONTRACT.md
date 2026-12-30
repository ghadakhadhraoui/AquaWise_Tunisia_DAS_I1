# 05 · Integration package — MS2 Agro-Environment (Ghada) ↔ MS4 Water Demand (Omar)

Status words: **VERIFIED IN CODE** = both sides read at commit 29bcdae · **TESTED WITH MOCK** = MS4 test against a fake
MS2 HTTP server · **LIVE** = run against the real MS2 (not done yet) · **PROPOSED** = needs your agreement.

| Direction | What | Status |
|---|---|---|
| MS4 → MS2 | `GET /internal/weather/daily` (weekly plan, one-day plan without ET0) | VERIFIED IN CODE, TESTED WITH MOCK (incl. timeout) |
| MS4 → MS2 | `GET /api/v1/climate/historical` (season estimate for MS5) | VERIFIED IN CODE, TESTED WITH MOCK |
| MS2 → MS4 | nothing: MS2 does not call MS4 and does not read MS4 events | — |

Example values: see [09-TEAM-SCENARIO.md](09-TEAM-SCENARIO.md) (plot at lat 35.68, lon 10.10; week 2027-07-05 → 07-11).

## 1. What MS4 needs from MS2

OpenFeign by the Eureka name **`ms2-agro-environment`**, inside the Docker network (not through the Gateway), with the
user's `Authorization: Bearer <token>` forwarded. Two Feign clients with their own timeouts:

| MS4 client | contextId | connect | read | Why |
|---|---|---|---|---|
| `client/ms2/WeatherClient.java` | `ms2-weather` | 2 s | 6 s | MS2 may call Open-Meteo (up to ~4.5 s) |
| `client/ms2/ClimateClient.java` | `ms2-climate` | 2 s | 16 s | the first climate answer reads ten past years |

### 1.1 `GET /internal/weather/daily?lat={lat}&lon={lon}&from={date}&to={date}`

Example: `GET http://ms2-agro-environment/internal/weather/daily?lat=35.68&lon=10.10&from=2027-07-05&to=2027-07-11`

| Parameter | Type | Rule |
|---|---|---|
| `lat`, `lon` | decimal degrees | the plot coordinates from MS1 |
| `from`, `to` | ISO date `yyyy-MM-dd` | both included; MS4 asks 1 to 7 days |

Answer 200 (your `DailyWeather` record, unchanged — one entry per day, here 2 of the 7 days shown):

```json
{
  "latitude": 35.68,
  "longitude": 10.10,
  "provider": "Open-Meteo",
  "fetchedAt": "2027-07-04T18:02:00Z",
  "stale": false,
  "demoData": false,
  "days": [
    { "date": "2027-07-05", "et0Mm": 6.0, "rainMm": 0.0, "temperatureC": 31.2, "dataKind": "FORECAST" },
    { "date": "2027-07-06", "et0Mm": 6.2, "rainMm": 0.0, "temperatureC": 32.0, "dataKind": "FORECAST" }
  ]
}
```

| Field | Type | Unit | Rule checked by MS4 → MS4 answer when broken |
|---|---|---|---|
| `latitude`, `longitude` | decimal | degrees | equal to the requested values → 422 `WEATHER_INVALID_DATA` |
| `provider` | text ≤ 255 | — | not null → 422 `WEATHER_PROVENANCE_MISSING` |
| `fetchedAt` | ISO instant | UTC | not null → 422 `WEATHER_PROVENANCE_MISSING` |
| `stale` | boolean | — | not null; saved and shown |
| `demoData` | boolean | — | not null → 422 `WEATHER_INVALID_DATA` |
| `days[].date` | ISO date | — | inside `from..to`, no duplicate → 422 `WEATHER_INVALID_DATA` |
| `days[].et0Mm` | decimal ≥ 0 | mm/day | one per day; missing/null → **422 `ET0_MISSING`** (MS4 never replaces it by 0) |
| `days[].rainMm` | decimal ≥ 0 | mm/day | one per day; null → 422 `RAIN_MISSING` (shown, not subtracted) |
| `days[].dataKind` | text | — | must be `FORECAST` → 422 `WEATHER_INVALID_DATA` |
| `days[].temperatureC` | decimal | °C | not used |

### 1.2 `GET /api/v1/climate/historical?lat={lat}&lon={lon}`

Used by the season estimate that MS5 asks for, and when a farmer saves a season
([13](13-SEASONAL-HISTORY.md)). Answer 200:

```json
{
  "latitude": 35.68, "longitude": 10.10,
  "provider": "Open-Meteo archive",
  "fromYear": 2016,
  "toYear": 2025,
  "computedAt": "2027-01-02T09:00:00Z", "dataKind": "...", "note": "...",
  "demoData": false,
  "months": [
    { "month": 7, "et0LowMm": 175, "et0TypicalMm": 186, "et0HighMm": 201,
      "rainLowMm": 0, "rainTypicalMm": 2, "rainHighMm": 6, "temperatureTypicalC": 29.1 }
  ]
}
```

MS4 reads only `provider`, `fromYear`, `toYear`, `computedAt` (saved seasons only), `demoData`, `months[].month`, `et0LowMm`, `et0TypicalMm`,
`et0HighMm` (record `ClimateClient.Climate`); the other fields are ignored. `month` 1–12; ET0 values are
**monthly totals in mm**. A month that MS4 needs and that is missing → MS4 answers
422 `ET0_MISSING`. A missing `provider`, year or `demoData`, a negative total or the same month twice → 422 too.

### 1.3 Status codes MS4 expects from MS2

| MS2 answers | Meaning | MS4 weekly | MS4 one-day plan | MS4 season |
|---|---|---|---|---|
| 200 | OK | continues | continues | continues |
| 400 `INVALID_WEATHER_REQUEST` | date outside the forecast window, `from` > `to` | 503 `WEATHER_UNAVAILABLE` | 400 "enter ET0 yourself" | 503 |
| 401 / 403 / 404 | token / access / unknown | 401 / 403 / 404 `WEATHER_…` | 503 | 401 / 403 / 404 |
| 503 `WEATHER_UNAVAILABLE`, timeout, down | — | 503 `WEATHER_UNAVAILABLE` | 503 | 503 |

## 2. What MS4 provides to MS2

Nothing. MS2 has no dependency on MS4.

## 3. Already implemented

| Side | What | Where |
|---|---|---|
| MS2 | daily weather with `FORECAST` days, 16-day real window, demo mode `MS2_WEATHER_DEMO=true` | `DailyWeatherController`, `DailyWeatherService`, `DailyWeather` |
| MS2 | historical monthly ET0 (low / typical / high of ten years) | `ClimateController`, `ClimateService` |
| MS2 | profile `docker`: every endpoint except health/Swagger needs a valid token | `ApiSecurity` |
| MS4 | two Feign clients, timeouts, field checks, error mapping | `client/ms2/*`, `client/FeignWeeklyPlanProvider.java`, `service/ForecastEt0Service.java`, `service/SeasonEstimateService.java` |
| MS4 | tests: good answer, missing ET0, wrong coordinates, 400, 503, timeout | `integration/FeignWeeklyPlanHttpTest`, `service/WaterPlanForecastTest`, `service/SeasonEstimatesTest` |

## 4. Missing or incompatible

- **Nothing is incompatible** in the code.
- Real mode only forecasts **today → today + 15 days**. A weekly plan for a later week fails (MS4 503). For a demo
  with fixed dates, start MS2 with `MS2_WEATHER_DEMO=true` (team decision, see the shared standard).
- Not tested live yet (no Docker on the MS4 computer). MS2 in Docker needs internet access for Open-Meteo.

## 5. What you (Ghada) need to do

1. **Nothing to implement.** Please keep: the same `latitude`/`longitude` echoed back, `dataKind: "FORECAST"` for
   forecast days, `et0Mm: null` (never `0`) when the value is unknown, and `demoData` always present.
2. Keep the answer time under 6 s for the forecast and 16 s for the climate (else MS4 answers 503).
3. Run the test below once the stack is up and tell me the result.

## 6. Test commands (PowerShell, stack started, `$FARMER` from [09](09-TEAM-SCENARIO.md))

```powershell
$from = (Get-Date).AddDays(1).ToString('yyyy-MM-dd'); $to = (Get-Date).AddDays(7).ToString('yyyy-MM-dd')
# /internal is closed at the Gateway: call it inside the Docker network
docker compose -f Backend/docker-compose.yml exec ms2 wget -qO- --header "Authorization: Bearer $FARMER" "http://127.0.0.1:8082/internal/weather/daily?lat=35.68&lon=10.10&from=$from&to=$to"
# Climate is public through the Gateway (farmer token)
Invoke-RestMethod "http://localhost:18080/ms2/api/v1/climate/historical?lat=35.68&lon=10.10" -Headers @{ Authorization = "Bearer $FARMER" } |
    Select-Object provider, fromYear, toYear, demoData -ExpandProperty months | Select-Object -First 3
# Out of the forecast window → 400 INVALID_WEATHER_REQUEST
docker compose -f Backend/docker-compose.yml exec ms2 wget -qO- --header "Authorization: Bearer $FARMER" "http://127.0.0.1:8082/internal/weather/daily?lat=35.68&lon=10.10&from=2030-01-01&to=2030-01-02"
```

Expected: 7 days, each with `et0Mm` ≥ 0, `rainMm` ≥ 0, `dataKind: FORECAST`, the same coordinates; 12 climate
months; then `wget: server returned error: HTTP/1.1 400`.

## 7. Acceptance checklist

- [ ] `/internal/weather/daily` returns one `FORECAST` day per requested date with `et0Mm` and `rainMm`.
- [ ] `latitude` / `longitude` in the answer equal the request.
- [ ] Unknown ET0 is `null`, never `0`.
- [ ] `/api/v1/climate/historical` returns 12 months with `et0LowMm`, `et0TypicalMm`, `et0HighMm`.
- [ ] Both answers arrive within 6 s and 16 s.
- [ ] Step 4 of [09-TEAM-SCENARIO.md](09-TEAM-SCENARIO.md) returns 201 with your ET0 values in `days[].et0Mm`.

## 8. Message for Ghada

> Hi Ghada! MS4 (water demand) calls MS2 with OpenFeign by the name `ms2-agro-environment`, forwarding the farmer's
> token: `GET /internal/weather/daily?lat&lon&from&to` for weekly plans and `GET /api/v1/climate/historical?lat&lon`
> for the season estimate of MS5. I checked `DailyWeather` and the climate answer: they match, so **you have nothing
> to implement**. Please keep the coordinates echoed back, `dataKind: FORECAST`, and `et0Mm: null` (not 0) when
> unknown. MS4 waits 6 s for the forecast and 16 s for the climate. For a demo with fixed dates we can start MS2 with
> `MS2_WEATHER_DEMO=true`. Full package: `Backend/water-demand-service/docs/05-MS2-CONTRACT.md`. Thanks!
