# MS2 Agro-Environment

> **Status, 30 December 2026.** The service is implemented. This page is the first design of the team, so words such as
> "proposed" or "not executed" describe that moment. The exact current API is in Swagger, and the test results are in
> [TEST-RESULTS.md](../Final/TEST-RESULTS.md).

PROPOSED business contract. Only GET /hello and GET /actuator/health are implemented. The reference handbook's statement that no endpoints exist refers to its proposed business paths.

Database ownership is environment_db (MySQL proposed). See [source handbook](../References/02_MS2_Agro_Environment_Student_Handbook.md).

## 7. API contract

All endpoints are PROPOSED. They do not exist in a repository yet. All need a JWT.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `GET /api/v1/environment/plots/{plotId}` | Soil, weather and climate summary of one plot, with sources and missing fields | Front end, MS3 | 200 | 401, 403, 404, 503 |
| `GET /api/v1/climate/historical?lat=&lon=&from=&to=` | Monthly low, typical, high of past years | Front end, MS4 | 200 | 400, 401, 503 |
| `GET /internal/weather/daily?lat=&lon=&from=&to=` | Daily ET0, rain, temperature for a list of days | MS4, MS6 | 200 | 400, 401, 503 |

Notes:

- `GET /internal/weather/daily` is a small addition to v1 (file 00, section 7). v1 says MS4 gets ET0 from MS2 but names no endpoint for it.
- Plot-scoped environment and alert requests ask MS1 for ownership and coordinates first. The two place paths (`lat`, `lon`) hold public grid data; any logged-in user may read them.

**Exchange 1: daily weather for MS4** (ILLUSTRATIVE / NOT EXECUTED)

```
GET /internal/weather/daily?lat=35.68&lon=10.10&from=2027-07-05&to=2027-07-11
Authorization: Bearer <Ahmed's token, forwarded by MS4>
```

```
200 OK

{ "latitude": 35.68, "longitude": 10.10,
  "provider": "Open-Meteo", "fetchedAt": "2027-07-04T18:02:00Z",
  "stale": false, "demoData": false,
  "days": [
    { "date": "2027-07-05", "et0Mm": 6.0, "rainMm": 0.0, "temperatureC": 29.5, "dataKind": "FORECAST" },
    { "date": "2027-07-06", "et0Mm": 6.0, "rainMm": 0.0, "temperatureC": 30.1, "dataKind": "FORECAST" }
  ] }
```

(The real answer has one line per day asked.) If one day has no ET0, that day has `"et0Mm": null`. MS2 does not fill the hole.

**Exchange 2: read dataset soil context** (PROPOSED / NOT EXECUTED)

The farmer reads GET /api/v1/environment/plots/{plotId}. MS2 first verifies ownership and obtains the coordinates from MS1, then looks up the selected dataset. No farmer-entered pH, texture or soil-upload body is accepted by this design.

If the dataset is unconfigured or does not cover the location, the proposed environment response keeps ph and texture null, labels the missing information UNKNOWN and explains the missing source/coverage. Available records retain datasetName, version, sourceRecordId and resolution metadata. A dataset value is never invented to complete a response.

> Superseded: PUT /api/v1/environment/plots/{plotId}/soil belonged to the earlier manual-entry proposal. It is not part of the current proposed API and is not implemented.

**The call MS2 makes to the provider** (ILLUSTRATIVE; the parameter names are VERIFIED on the Open-Meteo pages):

```
https://api.open-meteo.com/v1/forecast?latitude=35.68&longitude=10.10
  &daily=et0_fao_evapotranspiration,precipitation_sum&timezone=Africa%2FTunis&forecast_days=7
https://archive-api.open-meteo.com/v1/archive?latitude=35.68&longitude=10.10
  &start_date=2017-01-01&end_date=2026-12-31
  &daily=et0_fao_evapotranspiration,precipitation_sum&timezone=Africa%2FTunis
```


## 9. Events (asynchronous messages)

**MS2 does not publish and does not consume any event in the MVP.**

Why: MS3 and MS4 need the weather **before** they can answer the farmer. They must wait. That is a job for REST. Nothing in MS2 "happens" that others must hear about later.



## Data and rules

## 10. Business logic

**Rule 1: every value keeps its source.** Provider, fetch time, unit and label are saved with each number.

**Rule 2: stale and outage.** ASSUMED limit: 24 hours.

| Situation | MS2 answers |
|---|---|
| Snapshot fetched less than 24 hours ago | The snapshot, `stale: false` |
| Provider down, snapshot younger than 24 hours | The snapshot, `stale: true` |
| Provider down, no snapshot or an older one | 503 with code `WEATHER_UNAVAILABLE` |
| Demo mode | The saved demo file, `demoData: true` |

This answers the prediction question of chapter 3: after two days of outage, MS2 answers 503. MS4 then creates no plan.

**Rule 3: no invented values.** A missing day stays `null`. A missing pH stays `null`.

**Rule 4: private soil.** Read dataset-derived context for a plot only after MS1 confirms ownership. No farmer-facing soil write endpoint is planned.

**Rule 5: low, typical, high (ASSUMED simple rule).** Take the last 10 full years. For one calendar month, add the daily ET0 of each year: you get 10 monthly totals. Sort them. **Low** = the second smallest. **Typical** = the middle (the mean of the 5th and 6th). **High** = the second largest.

**Worked example (TEACHING EXAMPLE).** July totals of 10 years, sorted, in mm:

`170, 175, 180, 183, 185, 187, 190, 196, 201, 205`

- Low = 175. Typical = (185 + 187) ÷ 2 = 186. High = 201.

**What this does NOT prove.** It does not say what next July will be. It says what past Julys were, on a grid of about 11 to 25 km. That is why the label is SCENARIO.

**Edge cases**

1. Fewer than 10 years available: use what exists, save `fromYear` and `toYear`, and say it in the answer.
2. The newest days are missing in the historical data: it has a delay of about 5 days (VERIFIED). Do not treat this as an outage.



## Planned acceptance checks

## 14. Test plan

"Unit" = one rule tested alone. "Integration" = your service with its database, a token and a fake MS1 or fake provider. "Demo" = shown live.

| # | Kind | Scenario | Expected |
|---|---|---|---|
| 1 | Integration | Owner reads the environment of his plot | 200 with weather, provider, `fetchedAt` |
| 2 | Integration | Second user reads the same plot | 403; no soil in the answer |
| 3 | Unit | Dataset record has no pH or the location is uncovered | ph remains null with UNKNOWN and a missing-data explanation |
| 4 | Unit | Dataset contains invalid pH or unsupported units | Reject the invalid source value; return unknown soil information, not an invented correction |
| 5 | Integration | Provider times out; snapshot 3 hours old | 200, `stale: true` |
| 6 | Integration | Provider times out; snapshot 30 hours old | 503 `WEATHER_UNAVAILABLE` |
| 7 | Unit | One forecast day has no ET0 | That day has `et0Mm: null`; no average is inserted |
| 8 | Unit | The ten July totals of chapter 10 | Low 175, typical 186, high 201 |
| 9 | Integration | MS1 does not answer | 503; no private plot soil context is returned |
| 10 | Unit | `from` after `to`, or latitude 120 | 400 |
| 11 | Demo | Demo mode on | Answer has `demoData: true` and the screen says "demo data" |



These business acceptance checks are NOT EXECUTED. Proposed failure responses include 503 for unavailable required dependencies. A denied owner check propagates 403. Java callers forward the validated user JWT.

## UML response view

EnvironmentContext is the diagram name for the PROPOSED GET environment response. Dashed dependencies show its weather, climate, dataset-sourced soil and optional soil-map inputs. It is a response DTO, with no table or implemented Java class.

## Planned alert-rule and notification extension

The canonical [updated MS2 handbook](../References/02_MS2_Agro_Environment_Student_Handbook.md#environmental-alerts-and-notifications-design-extension) now includes the planned POST/GET/PUT/DELETE rule endpoints, GET plot alerts and PATCH read endpoint, request validation, proposed tables, ownership, provider and Angular workflow. These business endpoints do not exist in the runnable main submission.
