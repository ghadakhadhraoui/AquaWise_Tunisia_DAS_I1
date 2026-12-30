# 13 · Seasonal estimate history

A farmer can save a seasonal estimate, read it later, compare two of them, and delete one.
Swagger: tag "Seasonal estimate history". Code: `service/SeasonalHistoryService.java`.

## 1. Why MS4 saves them

- MS3 gives no Kc for a planting that is closed. After the harvest the season cannot be calculated again.
- MS2 replaces its climate summary when a newer year is complete. The old values are then gone.
- With the inputs saved, anyone can do the calculation again by hand.

Only `POST /season` saves. Looking at the budget in MS5 calls the **internal** endpoint, which never saves.

## 2. Endpoints

Base path `/api/v1/water-estimates/season` (through the Gateway: `/ms4/api/v1/...`). Token with role `farmer` needed.

| Method and path | Success | Meaning |
|---|---|---|
| `POST /` | 201 or 200 | 201: saved, or brought back after a delete. 200: already saved, nothing new |
| `GET /?plotId=` | 200 | your estimates of a plot, newest first, at most 100, with totals |
| `GET /{id}` | 200 | every input and the three scenarios |
| `GET /compare?first=&second=` | 200 | differences, second minus first |
| `DELETE /{id}` | 204 | soft delete |

| Error | Code | When |
|---|---|---|
| 400 | `INVALID_SEASON_REQUEST` | bad UUID or month, months not 1 to 12, label above 100 characters |
| 400 | `SAME_ESTIMATE` | the same id twice in a comparison |
| 401 | `AUTHENTICATION_REQUIRED` | no token or a bad token |
| 403 | `ACCESS_DENIED` / `ESTIMATE_NOT_OWNED` / `CROP_NOT_OWNED` / `FARM_NOT_OWNED` | no farmer role / not your estimate / not your planting or plot |
| 404 | `ESTIMATE_NOT_FOUND` / `CROP_NOT_FOUND` / `FARM_NOT_FOUND` | unknown or deleted estimate / unknown planting or plot |
| 422 | `KC_MISSING`, `KC_DUPLICATE_DATE`, `KC_INVALID_DATA` | the daily Kc of MS3 is not complete or not consistent |
| 422 | `PLANTING_DATA_MISSING`, `PLANTING_INVALID_DATA`, `OUTSIDE_SEASON` | season unknown, or no crop in the field in these months |
| 422 | `CROP_DATA_REFUSED` | MS3 refused, for example because the planting is closed |
| 422 | `PLOT_DATA_MISSING`, `PLOT_INVALID_DATA` | no area or coordinates, or an impossible efficiency |
| 422 | `ET0_MISSING`, `CLIMATE_DATA_MISSING`, `CLIMATE_INVALID_DATA` | the climate of MS2 is not complete or not consistent |
| 422 | `ESTIMATES_NOT_COMPARABLE` | see section 5 |
| 503 | `CROP_`, `FARM_` or `CLIMATE_SERVICE_UNAVAILABLE` | MS3, MS1 or MS2 is down: nothing is saved |

### Save

```
POST /api/v1/water-estimates/season
{ "plantingId": "7b0c0000-0000-4000-8000-000000000012", "fromMonth": "2027-07", "months": 1, "label": "First try" }
```

```
201 Created
Location: /api/v1/water-estimates/season/5e1f0000-0000-4000-8000-000000000051

{ "id": "5e1f0000-0000-4000-8000-000000000051", "label": "First try",
  "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "fromMonth": "2027-07", "months": 1,
  "methodVersion": "fao56-single-kc-v1", "resultKind": "SCENARIO", "demoData": false,
  "createdAt": "2026-12-30T10:15:00.123456Z",
  "inputs": {
    "cropCode": "TOMATO", "cropProfileVersion": 1, "kcSource": "FAO-56 Table 11 and FAO-56 Table 12",
    "seasonFirstDay": "2027-04-01", "seasonLastDay": "2027-08-23",
    "areaM2": 5000, "efficiencyFraction": 0.9, "efficiencyKind": "DECLARED",
    "latitude": 35.68, "longitude": 10.1,
    "climateProvider": "Open-Meteo archive", "climateFromYear": 2016, "climateToYear": 2025,
    "climateComputedAt": "2026-12-30T01:51:11.105760Z" },
  "scenarios": [
    { "scenario": "LOW", "months": [ ... ], "totals": { ... } },
    { "scenario": "TYPICAL",
      "months": [ { "month": "2027-07", "daysInMonth": 31, "seasonDays": 31, "pastMonthEt0Mm": 186, "et0Mm": 186,
                    "meanKc": 1.15, "etcMm": 213.9, "cropUseM3": 1069.5, "grossM3": 1188.333333333333 } ],
      "totals": { "etcMm": 213.9, "cropUseM3": 1069.5, "grossM3": 1188.333333333333, "grossKind": "SCENARIO" } },
    { "scenario": "HIGH", "months": [ ... ], "totals": { ... } } ],
  "limits": [ "Built from past years. Not a prediction.", "Reference crop water use, not a pumping order.",
              "Rain is not subtracted." ] }
```

The body gives only the planting, the period and a label. An owner, a result or a climate value in the body is ignored.

### Compare (one scenario shown; only the efficiency changed from 0.9 to 0.8)

```
GET /api/v1/water-estimates/season/compare?first=<id>&second=<id>

{ "firstId": "...", "secondId": "...",
  "changedInputs": [ { "field": "efficiencyFraction", "first": "0.9", "second": "0.8" } ],
  "scenarios": [
    { "scenario": "TYPICAL",
      "months": [ { "firstMonth": "2027-07", "secondMonth": "2027-07", "changedInputs": [],
                    "etcMm": { ... }, "cropUseM3": { ... }, "grossM3": { ... } } ],
      "etcMm":     { "first": 213.9, "second": 213.9, "change": 0, "changePercent": 0 },
      "cropUseM3": { "first": 1069.5, "second": 1069.5, "change": 0, "changePercent": 0 },
      "grossM3":   { "first": 1188.333333333333, "second": 1336.875, "change": 148.541666666667,
                     "changePercent": 12.5 } } ],
  "monthsOnlyInFirst": [], "monthsOnlyInSecond": [],
  "notes": [ "Months are matched by calendar month. ...", "The changed inputs are listed as facts. ..." ] }
```

(`changePercent` is rounded here; the API keeps 16 significant digits. Round only on the screen.)

## 3. Calculation, for each month and scenario

| Step | Formula | July, TYPICAL |
|---|---|---|
| Past ET0 for the days with a crop | `et0Mm = pastMonthEt0Mm × seasonDays / daysInMonth` | 186 × 31 / 31 = 186 mm |
| Mean Kc | mean of the daily Kc of these days | 1.15 |
| Crop evapotranspiration | `etcMm = et0Mm × meanKc` | 213.9 mm |
| Crop use | `cropUseM3 = etcMm × areaM2 / 1000` | 1069.5 m³ |
| Gross volume | `grossM3 = cropUseM3 / efficiency` | 1188.33 m³ |

LOW, TYPICAL and HIGH use the second smallest, the middle and the second largest past month of MS2.

**No invented value.** Every day needs exactly one Kc, and every month needs its three past ET0 values.
Unknown efficiency is accepted: the crop use is saved and `grossM3` stays `null` (never 0, never efficiency 1).
`demoData` is true as soon as **one** of MS1, MS2 or MS3 says that its answer is a demonstration.

## 4. Database and duplicates

| Table | One row for | Important columns |
|---|---|---|
| `seasonal_estimate` | one saved estimate | owner, inputs, sources, climate years, `method_version`, `created_at`, `deleted_at`, `fingerprint` |
| `seasonal_estimate_month` | one month of one scenario | `past_month_et0_mm`, `season_days`, `mean_kc`, `etc_mm`, `crop_use_m3`, `gross_m3` |

- The estimate and all its months are saved in **one transaction**: all or nothing.
- `fingerprint` is a SHA-256 of the period, the inputs and the results. The label and the timestamps are not in it.
- The unique key (`owner_sub`, `fingerprint`) refuses a second identical row. With a double click, one request saves; the
  database refuses the other one, which then returns the saved row.
- Different input or period → different fingerprint → new row. Nothing is overwritten.
- `DELETE` only sets `deleted_at`. Saving the same estimate again clears it: same id, same values, same `createdAt`.
  A new label replaces the old one only in this case.

## 5. Rules of the comparison

1. Both estimates belong to you, else 403.
2. Same plot, same `methodVersion`, both real or both demonstration, at least one common calendar month. Else 422.
   Two crops on the same plot can be compared: `cropCode` is then in `changedInputs`.
3. Months are matched by calendar month (July 2027 with July 2028). An estimate has at most 12 months, so July appears once.
4. The totals count only the shared months. The others are in `monthsOnlyInFirst` and `monthsOnlyInSecond`.
5. An unknown value gives an unknown difference (`null`). A first value of 0 gives no percentage.
6. `changedInputs` are facts, **not a cause**. When several inputs change together, MS4 does not say how much each one counts.

## 6. Tests

`service/SeasonInputChecksTest` (provider answers), `service/SeasonalComparisonTest` (comparison rules),
`integration/SeasonalHistoryIntegrationTest` (database, eight saves at the same time, rollback, MS5 JSON),
`integration/SeasonalHistoryHttpTest` (signed tokens, Feign over HTTP, providers down).

`SeasonalHistoryIntegrationTest` uses H2. To run it on MySQL, give it an **empty, disposable** database whose name contains
`test` with `SEASON_TEST_DB_URL`, `SEASON_TEST_DB_USER` and `SEASON_TEST_DB_PASSWORD`. It deletes seasonal rows before
every test, so never use the database of the project (the test refuses a name without `test`).

## 7. Limits

- The mean Kc of each month is saved, not each daily Kc. The daily values can be found again with `cropProfileVersion`.
- A closed planting can be read and compared, but a new estimate of it cannot be calculated (MS3 refuses).
- The estimate is crop demand only. Water sources and deliveries belong to MS5.
- Past years only as LOW, TYPICAL and HIGH: MS2 does not give year-by-year values.

## 8. Checked on the real Docker stack (30 Dec 2026)

Only the MS4 container was rebuilt and replaced. All requests went through the Gateway with Keycloak tokens.

| Check | Result |
|---|---|
| Hibernate added the two tables to the existing MySQL database | yes; every older row is unchanged |
| Five endpoints, duplicates, eight parallel saves, delete and restore, comparison | 44 checks passed |
| No or bad token / `viewer` / other farmer | 401 / 403 / 403 |
| Real MS1, MS2 (Open-Meteo archive 2016-2025) and MS3 data | `demoData` false; same numbers as an independent calculation |
| Test planting really harvested in MS3 | saved estimate still readable; new calculation refused with 422 |
| MS5 budget | same numbers as the saved estimate; no row saved by MS5 |
| `validation/ms4/check.cmd test` | SCENARIO PASSED |

A `Duplicate entry ... uq_seasonal_estimate_content` warning in the MS4 log is normal after a double click: the unique key
refused the second row and the farmer received the saved one. Not tested on the real stack: stopping MS1, MS2 or MS3
(covered by `SeasonalHistoryHttpTest`).
