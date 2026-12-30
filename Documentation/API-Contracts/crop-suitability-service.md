# MS3 Crop Suitability & Seasons

> **Status, 30 December 2026.** The service is implemented. This page is the first design of the team, so words such as
> "proposed" or "not executed" describe that moment. The exact current API is in Swagger, and the test results are in
> [TEST-RESULTS.md](../Final/TEST-RESULTS.md).

PROPOSED business contract. Only GET /hello and GET /actuator/health are implemented. The reference handbook's statement that no endpoints exist refers to its proposed business paths.

Database ownership is crop_db (MySQL proposed). See [source handbook](../References/03_MS3_Crop_Suitability_and_Seasons_Student_Handbook.md).

## 7. API contract

All endpoints are PROPOSED. They do not exist in a repository yet. All need a JWT.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `GET /api/v1/crops` | List the supported crops with their sources | Front end | 200 | 401 |
| `POST /api/v1/crop-assessments` | Run the three checks for one or more crops on a plot | Front end | 201 | 400, 401, 403, 404, 503 |
| `POST /api/v1/plantings` | Confirm a crop and a planting date for a plot | Front end | 201 | 400, 401, 403, 404, 409, 503 |
| `GET /api/v1/plantings?plotId=` | My plantings on a plot | Front end | 200 | 401, 403 |
| `GET /internal/plantings/{id}/kc?from=&to=` | Kc for each day between two dates | MS4 | 200 | 401, 403, 404, 422 |

`GET /api/v1/crops` and `GET /api/v1/plantings` are small additions to v1 (file 00, section 7).

**Exchange 1: assessment** (ILLUSTRATIVE / NOT EXECUTED)

```
POST /api/v1/crop-assessments
Authorization: Bearer <Ahmed's token>

{ "plotId": "c41d0000-0000-4000-8000-000000000007",
  "plantingDate": "2027-04-20", "cropCodes": ["TOMATO"] }
```

```
201 Created

{ "plotId": "c41d0000-0000-4000-8000-000000000007", "plantingDate": "2027-04-20",
  "results": [ {
    "cropCode": "TOMATO", "profileVersion": 1,
    "checks": [
      { "name": "PLANTING_WINDOW", "result": "PASS",
        "reason": "April is inside the source months (April, May).",
        "source": "FAO-56 Table 11, tomato, Mediterranean row" },
      { "name": "SEASON_TEMPERATURE", "result": "WARNING",
        "reason": "April is below and July, August are above the best range 20-27 C. All months are inside 7-35 C.",
        "source": "ECOCROP tomato sheet; typical months from MS2 (SCENARIO)" },
      { "name": "SOIL_PH", "result": "WARNING",
        "reason": "Declared pH 8.1 is above the table range 5.0-7.5. Global table; not a local judgment.",
        "source": "ECOCROP tomato sheet; pH DECLARED by the farmer" }
    ] } ],
  "note": "These checks are a first screen. They are not advice from an agronomist." }
```

**Exchange 2: Kc for MS4** (ILLUSTRATIVE / NOT EXECUTED)

```
GET /internal/plantings/7b0c0000-0000-4000-8000-000000000012/kc?from=2027-07-05&to=2027-07-11
Authorization: Bearer <Ahmed's token, forwarded by MS4>
```

```
200 OK

{ "plantingId": "7b0c0000-0000-4000-8000-000000000012",
  "plotId": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "cropCode": "TOMATO", "profileVersion": 1,
  "source": "FAO-56 Tables 11 and 12",
  "days": [
    { "date": "2027-07-05", "dayIndex": 77, "stage": "MID", "kc": 1.15 },
    { "date": "2027-07-06", "dayIndex": 78, "stage": "MID", "kc": 1.15 }
  ] }
```

(The real answer has one line per day.) A date after the last day of the season gives 422 with code `DATE_OUTSIDE_SEASON`. A second user's token gives 403.


## 9. Events (asynchronous messages)

**MS3 does not publish and does not consume any event in the MVP.**

Why: MS4 needs Kc **before** it can compute. It must wait for the answer. That is REST.

One weak point to know: when a planting becomes HARVESTED, MS4 and MS5 are not told. Old plans simply end. A "planting closed" event could fix this later (chapter 17).



## Data and rules

## 10. Business logic

MS3 owns two pieces of logic. It owns **no** water formula.

**Logic 1: Kc of a day** (formula from FAO-56, chapter 6)

- Day 1 is the planting date.
- First stage: Kc = `kcIni`. Middle stage: Kc = `kcMid`.
- In the second and the last stage, Kc moves in a straight line:

`Kc(day) = Kc before + (day − days of all earlier stages) ÷ days of this stage × (Kc after − Kc before)`

**Worked example: tomato, day 50.** Earlier stage: 30 days. This stage: 40 days, from 0.60 to 1.15.

`Kc = 0.60 + (50 − 30) ÷ 40 × (1.15 − 0.60) = 0.60 + 0.5 × 0.55 = 0.875`

This answers the prediction question of chapter 3.

More points to test: day 10 → 0.60. Day 77 → 1.15. Day 130 → 1.15 + (130 − 115) ÷ 30 × (0.80 − 1.15) = 0.975.

**Logic 2: the three checks**

| Check | PASS | WARNING | UNKNOWN |
|---|---|---|---|
| Planting window | The month of the date is in `plantingMonths` | It is not | Never (the profile always has months) |
| Season temperature | Every season month's typical temperature is inside the best range | At least one month is outside the best range. The reason names the months, and says if a month is outside the wide range | MS2 gave no answer, or the profile has no range |
| Soil pH | The declared pH is inside the range | It is outside. The reason says "global table; not a local judgment" | No pH declared, or the profile has no range |

There is no FAIL and no total score.

**What the result does NOT prove.** A PASS does not promise a harvest. A WARNING does not forbid the crop. The tables are global and old. The pH is what the farmer typed. The temperatures are a grid of several kilometres.

**Edge cases**

1. MS2 is down: two checks are UNKNOWN, with the reason "environment data not available now". The assessment is still returned with status 201.
2. A plot already has an ACTIVE planting: a second one is refused with 409. The farmer must close the first.



## Planned acceptance checks

## 14. Test plan

"Unit" = one rule tested alone. "Integration" = your service with its database, a token and fake MS1 and MS2. "Demo" = shown live.

| # | Kind | Scenario | Expected |
|---|---|---|---|
| 1 | Unit | Tomato, day 10, 50, 77, 130 | Kc 0.60, 0.875, 1.15, 0.975 |
| 2 | Unit | Tomato, day 146 | 422 `DATE_OUTSIDE_SEASON` |
| 3 | Unit | Tomato planted in November | Window check WARNING |
| 4 | Unit | No pH from MS2 | pH check UNKNOWN; no assumed value |
| 5 | Unit | pH 8.1 | pH check WARNING with the words "global table" |
| 6 | Integration | MS2 does not answer | 201; temperature and pH checks UNKNOWN |
| 7 | Integration | MS1 does not answer | 503; nothing saved |
| 8 | Integration | Second user asks Kc of Ahmed's planting | 403 |
| 9 | Integration | Second ACTIVE planting on the same plot | 409 |
| 10 | Unit | Bell pepper (no ecology values loaded) | Temperature and pH checks UNKNOWN |
| 11 | Unit | Search every answer for the words "FAIL", "best", "score" | None found |
| 12 | Demo | Change the planting date from April to November | The window line changes from PASS to WARNING |



These business acceptance checks are NOT EXECUTED. Proposed failure responses include 503 for unavailable required dependencies. A denied owner check propagates 403. Java callers forward the validated user JWT.
