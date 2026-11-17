# MS1 Farm & Plot Management

PROPOSED business contract. Only GET /hello and GET /actuator/health are implemented. The reference handbook's statement that no endpoints exist refers to its proposed business paths.

Database ownership is farm_db (MySQL proposed). See [source handbook](../References/01_MS1_Farm_and_Plot_Student_Handbook.md).

## 7. API contract

All endpoints are PROPOSED. They do not exist in a repository yet. Public endpoints need a JWT.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `POST /api/v1/farms` | Create a farm for the logged-in user | Front end | 201 | 400, 401 |
| `GET /api/v1/farms` | List my farms | Front end | 200 | 401 |
| `POST /api/v1/farms/{farmId}/plots` | Add a plot to my farm | Front end | 201 | 400, 401, 403, 404, 409 |
| `GET /api/v1/plots/{plotId}` | Plot area, location, irrigation setup | Front end, MS3, MS4 | 200 | 401, 403, 404 |
| `PUT /api/v1/plots/{plotId}/irrigation-setup` | Set method, efficiency, flow | Front end | 200 | 400, 401, 403, 404 |
| `GET /internal/plots/{plotId}/access` | "May this user use this plot?" plus location | MS2, MS3, MS6 | 200 | 401, 403, 404 |
| `GET /internal/farms/{farmId}/access` | "May this user use this farm?" | MS5 | 200 | 401, 403, 404 |

Notes:

- `PUT .../irrigation-setup` and `GET /internal/farms/{farmId}/access` are small additions to v1 (file 00, section 7).
- The two `/internal/` paths have no Gateway route. They still need the user's token. The calling service forwards it.

**Exchange 1: create a plot** (ILLUSTRATIVE / NOT EXECUTED)

```
POST /api/v1/farms/9e2b0000-0000-4000-8000-000000000003/plots
Authorization: Bearer <Ahmed's token>

{ "name": "Plot A", "areaM2": 5000,
  "irrigationMethod": "DRIP", "efficiencyFraction": 0.90 }
```

```
201 Created

{ "id": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "name": "Plot A", "areaM2": 5000,
  "latitude": 35.68, "longitude": 10.10, "locationSource": "FARM",
  "irrigationMethod": "DRIP",
  "efficiencyFraction": 0.90, "efficiencyKind": "DECLARED",
  "flowLps": null, "archived": false }
```

What happened: MS1 read `sub` from the token, found the farm, saw the same owner, saved the plot. The body has no owner field.

**Exchange 2: another user asks for access** (ILLUSTRATIVE / NOT EXECUTED)

```
GET /internal/plots/c41d0000-0000-4000-8000-000000000007/access
Authorization: Bearer <Salma's token, forwarded by MS2>
```

```
403 Forbidden

{ "code": "PLOT_NOT_OWNED", "message": "This plot belongs to another user.", "missing": [] }
```

With Ahmed's token the answer is:

```
200 OK

{ "plotId": "c41d0000-0000-4000-8000-000000000007",
  "farmId": "9e2b0000-0000-4000-8000-000000000003",
  "ownerSub": "ahmed-123", "allowed": true,
  "latitude": 35.68, "longitude": 10.10, "locationSource": "FARM" }
```


## 9. Events (asynchronous messages)

**MS1 does not publish and does not consume any event in the MVP.**

Why: other services need the owner answer **now**, before they act. An event arrives "later". "Later" is too late for a security check. So MS1 uses only REST.

A possible event later (not MVP): "plot archived". It needs a team decision (chapter 17).



## Data and rules

## 10. Business logic

**Rule 1: the owner comes from the token.** When a farm is created, `ownerSub = sub of the token`. If the body contains an owner field, MS1 ignores it. So Salma cannot create or read data as Ahmed. This answers the prediction question of chapter 3: no, MS1 does not believe her.

**Rule 2: every access is checked.** For a plot: find the plot, find its farm, compare `farm.ownerSub` with the token's `sub`. Different → 403. Plot not found → 404.

**Rule 3: location fallback.** If the plot has no latitude and longitude, answer with the farm's. Add `"locationSource": "FARM"`. Otherwise `"PLOT"`.

**Rule 4: valid numbers.** `areaM2 > 0`. `0 < efficiencyFraction ≤ 1`. `flowLps > 0`. Latitude from −90 to 90, longitude from −180 to 180.

**Rule 5: plot areas and farm area.** Only if the farm has an `areaM2`: the sum of plot areas must not be bigger. ASSUMED: the farm area means the whole land.

**Worked example (TEACHING EXAMPLE).** Farm area 10,000 m². Plot A 5,000. Plot B 3,000. Ahmed adds Plot C 4,000. Sum = 12,000 > 10,000. MS1 answers 409 with code `PLOT_AREA_EXCEEDS_FARM`.

**What MS1's answer does NOT prove.** The area is DECLARED. MS1 does not check it on a map. The efficiency is what the farmer believes.

**Edge cases**

1. Efficiency unknown: store `null` and `UNKNOWN`. MS4 will then give no gross volume.
2. A plot is archived: `GET` still works for the owner, so old plans stay readable. New plantings on it are refused by MS3 when it sees `archived: true`.



## Planned acceptance checks

## 14. Test plan

"Unit" = one rule tested alone. "Integration" = your service with its database and a token. "Demo" = shown live.

| # | Kind | Scenario | Expected |
|---|---|---|---|
| 1 | Integration | Create a farm with a valid token | 201; `ownerSub` equals the token's `sub` |
| 2 | Integration | Create a farm with another user's ID in the body | 201; the stored owner is still the token's `sub` |
| 3 | Unit | Plot with `areaM2 = 0` or negative | 400 |
| 4 | Unit | `efficiencyFraction = 1.5` | 400 |
| 5 | Unit | Plot without location | Answer uses the farm location, `locationSource = FARM` |
| 6 | Integration | Second user reads the first user's plot | 403, no plot data in the answer |
| 7 | Integration | Unknown plot ID | 404 |
| 8 | Integration | No token | 401 |
| 9 | Unit | Plot areas bigger than the farm area | 409 |
| 10 | Unit | Efficiency not given | Stored as `null`, kind `UNKNOWN`, never 0 |
| 11 | Demo | Access check through the Gateway on `/internal/...` | 404: no route |



These business acceptance checks are NOT EXECUTED. See [actual verification](../VERIFICATION.md) and [contract decisions](../REFERENCE-DECISIONS.md). Proposed failure responses include 503 for unavailable required dependencies. A denied owner check propagates 403. Java callers forward the validated user JWT.

## Audit clarification

The draft create-plot errors include 409 PLOT_AREA_EXCEEDS_FARM, matching the handbook business-rule example. This corrects the source table omission without changing the source handbook or implementing an endpoint. See D06 in REFERENCE-DECISIONS.md.
