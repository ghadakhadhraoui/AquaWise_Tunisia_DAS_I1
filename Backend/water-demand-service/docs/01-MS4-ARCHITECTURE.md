# 01 · MS4 Water Demand Estimates — Architecture

## Responsibilities

MS4 answers one question: **how much water does this crop need?**
It uses the FAO-56 single crop coefficient method:

| Quantity | Formula | Unit |
|---|---|---|
| Crop evapotranspiration | `ETc = ET0 × Kc` | mm/day |
| Crop water use | `cropUse = ETc × area / 1000` | m³ |
| Gross water | `gross = cropUse / efficiency` | m³ |

MS4 owns:

| Feature | Endpoint | Data from |
|---|---|---|
| Preview (nothing saved) | `GET /api/v1/water-estimates/preview` | the caller |
| One-day water plan | `POST /api/v1/water-plans` | MS1 (+ MS2 when ET0 is not given) |
| Weekly plan CRUD + revisions | `/api/v1/water-estimates/week/**` | MS3 → MS1 → MS2 |
| Seasonal scenario (for MS5, not saved) | `POST /internal/water-estimates/season` | MS3, MS1, MS2 climate |
| Seasonal history: save, list, read, compare, delete ([13](13-SEASONAL-HISTORY.md)) | `/api/v1/water-estimates/season/**` | MS3, MS1, MS2 climate to save; only the MS4 database for the rest |

MS4 does **not** own plots (MS1), weather (MS2), crops (MS3), water supply (MS5) or irrigation records (MS6).

## Architecture diagram

```
 Browser (Angular, Keycloak login)
        │  Bearer token
        ▼
 nginx /api/*  ──►  API Gateway :8080 (host 18080)   checks JWT + role farmer, denies /ms*/internal/**
                         │ lb://ms4-water-demand  (Eureka, StripPrefix=1: /ms4/x → /x)
                         ▼
 ┌────────────────────────── MS4 :8084 ───────────────────────────┐
 │ security   SecurityConfig: JWT check again, role farmer, JSON 401/403
 │ controller WeeklyPlanController, WaterPlanController, ...      │
 │ service    WeeklyPlanService, WaterPlanService, ...            │
 │ calculator WaterDemandCalculator (pure math)                   │
 │ client     FeignWeeklyPlanProvider → ms1 / ms2 / ms3 clients ──┼──► MS1, MS2, MS3 (OpenFeign, Eureka names)
 │ repository WeeklyPlanStore, WaterPlanRepository, PlanEventRepository
 │ messaging  PlanOutbox ─────────────────────────────────────────┼──► RabbitMQ exchange aquawise.events
 └───────────────┬────────────────────────────────────────────────┘        │ water.plan.created / revised / deleted
                 ▼                                                          ▼
          MySQL water_estimate_db (MS4 only)                       MS5 (ms5.water-plan), MS6 (ms6.water-plan)
```

## Complete request flow — `POST /api/v1/water-estimates/week`

1. The front end sends `{plantingId, startDate, days}` with the Keycloak token to `/api/ms4/...`.
2. The Gateway checks the token and the `farmer` role, then forwards it to a MS4 instance found in Eureka.
3. `SecurityConfig` checks the token again (signature, issuer, expiry, role). The owner is the token's `sub`.
4. `WeeklyPlanController` → `WeeklyPlanService.create()` checks 1 ≤ days ≤ 7 and the date range.
5. `FeignWeeklyPlanProvider` calls, in order, with the same token:
   MS3 `GET /internal/plantings/{id}/kc` → MS1 `GET /api/v1/plots/{plotId}` → MS2 `GET /internal/weather/daily`.
   Each answer is checked (UUIDs, dates, `FORECAST` days, efficiency kind).
6. Missing Kc, ET0 or rain → **422**. Provider down or timeout → **503**. Provider 401/403/404 → same code.
   **Nothing is saved** in these cases.
7. `WaterDemandCalculator.calculateDay()` computes each day with exact decimals.
8. `WeeklyPlanStore.save()` runs **one transaction**: plan identity (row lock), new revision, days, outbox event.
9. After the commit, `PlanOutbox.send()` publishes the event. If RabbitMQ is down, the plan is still saved and
   the event is sent again every 20 s.
10. MS4 answers **201 Created** with a `Location` header and the full plan.

## Database responsibilities (`water_estimate_db`, MS4 only)

| Table | Entity | Meaning |
|---|---|---|
| `week_plan` | `WeekPlan` | Identity: owner + planting + start date (unique). `latest_revision`, `deleted_at` |
| `week_estimate` | `WeekEstimate` | One row per revision, with the inputs (area, efficiency, crop, weather source). Never updated |
| `daily_estimate` | `DailyEstimate` | One row per day of a revision |
| `water_plan` | `WaterPlan` | One-day plans |
| `seasonal_estimate` | `SeasonalEstimate` | One saved season with its inputs. Unique `owner_sub` + `fingerprint`; `deleted_at` |
| `seasonal_estimate_month` | `SeasonalEstimateMonth` | One month of one scenario of a saved season |
| `plan_event` | `PlanEvent` | Outbox: event JSON and whether RabbitMQ accepted it |

The schema comes from Hibernate `ddl-auto=update` (set by Docker Compose). It only adds tables or columns.
MS4 never reads another service's database: it only uses the APIs of MS1, MS2 and MS3.

## Communication diagram

| From → To | Kind | What |
|---|---|---|
| Front end → MS4 | HTTP via Gateway | preview, water-plans, week CRUD, season history |
| MS4 → MS1 | OpenFeign `ms1-farm-plot` | `/internal/plots/{id}/access`, `/api/v1/plots/{id}` |
| MS4 → MS2 | OpenFeign `ms2-agro-environment` | `/internal/weather/daily`, `/api/v1/climate/historical` |
| MS4 → MS3 | OpenFeign `ms3-crop-suitability` | `/internal/plantings/{id}`, `/internal/plantings/{id}/kc` |
| MS5 → MS4 | OpenFeign `ms4-water-demand` | `/internal/water-estimates/season`, `/api/v1/water-estimates/preview` |
| MS4 → MS5, MS6 | RabbitMQ `aquawise.events` | `water.plan.created`, `water.plan.revised`, `water.plan.deleted` |
