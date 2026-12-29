# 09 · One business scenario for the whole team

All five integration packages (04–08) use the same example values. The PowerShell script below plays the whole scenario
through the **shared** Docker stack (`Backend/docker-compose.yml`). Each teammate can run it to check their own part.

> Status: the script was written from the code at commit 29bcdae. It has **not been executed** yet because Docker is
> not installed on the MS4 computer. The first teammate who runs it should report the result.

## Example values (used in every package)

| Thing | Owner | Example value in the JSON examples | Live value in the script |
|---|---|---|---|
| Farmer user | Keycloak realm | `farmer` (role `farmer`); `farmer2` = other farmer; `viewer` = no `farmer` role | same |
| Farm | MS1 | `9e2b0000-0000-4000-8000-000000000003`, "Demo farm Kairouan", 20 000 m², lat 35.68, lon 10.10 | returned by MS1 |
| Plot | MS1 | `c41d0000-0000-4000-8000-000000000007`, "North plot", 5 000 m², DRIP, efficiency 0.90 | returned by MS1 |
| Crop | MS3 | `TOMATO`, profile version 1, stages 30/40/45/30 days, Kc 0.60 / 1.15 / 0.80 | `GET /api/v1/crops` |
| Planting | MS3 | `7b0c0000-0000-4000-8000-000000000012` (`publicId`), planted 2027-04-01, last day 2027-08-23 | planted today − 94 days |
| Week | MS4 | 2027-07-05 → 2027-07-11 (season days 96–102, stage MID, Kc 1.15) | tomorrow, 7 days |
| Weather day | MS2 | 2027-07-05: ET0 6.0 mm, rain 0.0 mm, `FORECAST` | real Open-Meteo forecast |
| Weekly plan | MS4 | `3f6a0000-0000-4000-8000-000000000041` | returned by MS4 |
| Result of one day | MS4 | ETc 6.9 mm, crop use 34.5 m³, gross 38.333… m³ | ET0 × 1.15, × 5, ÷ 0.9 |

Formula: `ETc = ET0 × Kc` (mm) · `crop use = ETc × area / 1000` (m³) · `gross = crop use / efficiency` (m³).

Why "planted today − 94 days": tomorrow is then day 96 of the season, so all seven days are in the MID stage
(days 71–115) with Kc 1.15. Why "tomorrow": the real MS2 forecast only covers today to today + 15 days.

## Order of the business flow

```
farmer ──Keycloak token──► Gateway :18080
  1. MS1  POST /ms1/api/v1/farms                    → farmId
  2. MS1  POST /ms1/api/v1/farms/{farmId}/plots     → plotId
  3. MS3  POST /ms3/api/v1/plantings                → publicId = plantingId
  4. MS4  POST /ms4/api/v1/water-estimates/week     → MS4 calls MS3 (/kc), MS1 (/plots), MS2 (/weather/daily)
                                                    → saves revision 1 → water.plan.created
  5. MS5  queue ms5.water-plan  → GET /ms5/api/water-plans shows the days
  6. MS6  queue ms6.water-plan  → GET /ms6/api/v1/irrigation-analytics shows plannedGrossM3
  7. MS4  PUT  …/week/{planId} {"days":3}           → revision 2 → water.plan.revised (MS6 removes 4 days)
  8. MS5  GET  /ms5/api/v1/seasonal-water-budget    → MS5 calls MS4 /internal/water-estimates/season (×3)
  9. MS4  DELETE …/week/{planId}                    → 204 → water.plan.deleted (needs MS5/MS6 binding)
```

## Script (PowerShell, from the repository root, stack started with `docker compose up -d --build`)

```powershell
# --- tokens (passwords are read from the shared realm file, nothing is typed) ---
function Get-AquaToken([string]$User) {
    $realm = Get-Content Documentation\aquawise-realm.json -Raw | ConvertFrom-Json
    $pass = ($realm.users | Where-Object username -eq $User).credentials[0].value
    $body = @{ client_id = 'aquawise-postman'; grant_type = 'password'; username = $User; password = $pass }
    (Invoke-RestMethod -Method Post 'http://localhost:8180/realms/aquawise/protocol/openid-connect/token' -Body $body).access_token
}
$FARMER = Get-AquaToken farmer; $FARMER2 = Get-AquaToken farmer2; $VIEWER = Get-AquaToken viewer
$H = @{ Authorization = "Bearer $FARMER" }
$G = 'http://localhost:18080'
function Send-Json([string]$Method, [string]$Url, $Body) {
    Invoke-RestMethod -Method $Method $Url -Headers $H -ContentType 'application/json' -Body ($Body | ConvertTo-Json -Depth 5)
}

# --- 1-2. MS1: farm and plot ---
$farm = Send-Json Post "$G/ms1/api/v1/farms" @{ name = 'Demo farm Kairouan'; latitude = 35.68; longitude = 10.10; areaM2 = 20000 }
$plot = Send-Json Post "$G/ms1/api/v1/farms/$($farm.id)/plots" @{ name = 'North plot'; areaM2 = 5000; latitude = 35.68;
          longitude = 10.10; irrigationMethod = 'DRIP'; efficiencyFraction = 0.90; flowLps = 1.5 }
"plot $($plot.id) efficiencyKind=$($plot.efficiencyKind)"          # expected: DECLARED

# --- 3. MS3: planting of tomato ---
$tomato = (Invoke-RestMethod "$G/ms3/api/v1/crops" -Headers $H) | Where-Object code -eq 'TOMATO'
$planted = (Get-Date).AddDays(-94).ToString('yyyy-MM-dd')
$planting = Send-Json Post "$G/ms3/api/v1/plantings" @{ plotId = $plot.id; cropId = $tomato.id; plantedOn = $planted }
$PLANTING = $planting.publicId                                     # the UUID that MS4 and MS5 use

# --- 4. MS4: weekly plan (calls MS3, MS1, MS2) ---
$start = (Get-Date).AddDays(1).ToString('yyyy-MM-dd')
$plan = Send-Json Post "$G/ms4/api/v1/water-estimates/week" @{ plantingId = $PLANTING; startDate = $start; days = 7 }
"plan $($plan.planId) revision=$($plan.revision) days=$($plan.days.Count) gross=$($plan.totals.grossM3)"   # revision=1 days=7

# --- 5-6. events received (wait for the outbox, at most 20 s) ---
Start-Sleep 25
(Invoke-RestMethod "$G/ms5/api/water-plans" -Headers $H) | Where-Object planId -eq $plan.planId | Measure-Object   # Count 7
$to = (Get-Date).AddDays(7).ToString('yyyy-MM-dd')
(Invoke-RestMethod "$G/ms6/api/v1/irrigation-analytics?plotId=$($plot.id)&from=$start&to=$to" -Headers $H).days |
    Select-Object date, plannedGrossM3                                                                              # 7 planned days

# --- 7. MS4: update → revision 2 with 3 days ---
$rev2 = Send-Json Put "$G/ms4/api/v1/water-estimates/week/$($plan.planId)" @{ days = 3 }
"revision=$($rev2.revision) days=$($rev2.days.Count)"              # revision=2 days=3
(Invoke-RestMethod "$G/ms4/api/v1/water-estimates/week/$($plan.planId)/revisions" -Headers $H).Count   # 2

# --- 8. MS5 → MS4 season estimate (internal call, inside Docker) ---
(Invoke-RestMethod "$G/ms5/api/v1/seasonal-water-budget?plantingId=$PLANTING&months=3" -Headers $H) | ConvertTo-Json -Depth 4

# --- security checks ---
curl.exe -s -o NUL -w "%{http_code}`n" "$G/ms4/api/v1/water-estimates/week/$($plan.planId)"                                   # 401
curl.exe -s -o NUL -w "%{http_code}`n" -H "Authorization: Bearer $VIEWER" "$G/ms4/api/v1/water-estimates/week/$($plan.planId)"  # 403
curl.exe -s -H "Authorization: Bearer $FARMER2" "$G/ms4/api/v1/water-estimates/week/$($plan.planId)"     # 403 PLAN_NOT_OWNED
curl.exe -s -o NUL -w "%{http_code}`n" -H "Authorization: Bearer $FARMER" -X POST "$G/ms4/internal/water-estimates/season"     # 403 (Gateway)

# --- 9. MS4: delete ---
curl.exe -s -o NUL -w "%{http_code}`n" -X DELETE -H "Authorization: Bearer $FARMER" "$G/ms4/api/v1/water-estimates/week/$($plan.planId)"  # 204
curl.exe -s -o NUL -w "%{http_code}`n" -H "Authorization: Bearer $FARMER" "$G/ms4/api/v1/water-estimates/week/$($plan.planId)"            # 404
```

## Expected results

| Step | Expected | Who checks |
|---|---|---|
| 1–2 | 201 twice, `efficiencyKind` = `DECLARED` | Yesmine (MS1) |
| 3 | 201, `status` = `ACTIVE`, `publicId` is a UUID | Noor (MS3) |
| 4 | 201, `revision` 1, 7 days, each `kc` 1.15, `etcMm` = `et0Mm` × 1.15, `cropUseM3` = `etcMm` × 5 | Omar (MS4), Ghada (MS2) for ET0 |
| 5 | 7 rows for this `planId` in MS5 | Emna (MS5) |
| 6 | 7 days with `plannedGrossM3` in MS6 | Firas (MS6) |
| 7 | `revision` 2, 3 days; MS5 and MS6 keep only 3 days | Omar, Emna, Firas |
| 8 | 200, three scenarios LOW / TYPICAL / HIGH | Emna, Omar |
| Security | 401, 403, 403 `PLAN_NOT_OWNED`, 403 | everyone |
| 9 | 204 then 404 | Omar; MS5/MS6 effect only after they bind `water.plan.deleted` |

When a step fails, the error JSON names the provider, for example `{"code":"WEATHER_UNAVAILABLE",...}` → MS2,
`{"code":"CROP_INVALID_DATA",...}` → MS3, `{"code":"FARM_NOT_OWNED",...}` → MS1. Logs: `docker compose logs ms4`.
