# Proposed domain data model

These are UML designs, not Java entities. Java source currently contains an application class and a hello controller per module. Each service owns one MySQL database with independent credentials. All stores and JPA mappings remain proposed. Cross-service UUIDs are references, with no foreign keys or ORM associations across databases.

## MS1 Farm & Plot Management

Database `farm_db`. [Class diagram](Diagrams/02-farm-plot-service.svg).

## 6. Data model and ownership

MS1 owns two tables. Types are PROPOSED.

**Table `farm`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID of the farm. MS1 creates it. |
| `ownerSub` | text | yes | User ID from the token. Never from the body. |
| `name` | text | yes | Name chosen by the farmer. |
| `latitude`, `longitude` | decimal | yes | Place of the farm, in degrees. Label: DECLARED. |
| `areaM2` | decimal | no | Total area of the farm. `null` if unknown. |
| `createdAt` | UTC time | yes | When the row was created. |

**Table `plot`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID of the plot. |
| `farmId` | UUID | yes | The farm of this plot. One farm has many plots. |
| `name` | text | yes | For example "Plot A". |
| `areaM2` | decimal | yes | Must be greater than 0. Label: DECLARED. |
| `latitude`, `longitude` | decimal | no | If empty, the farm location is used. |
| `irrigationMethod` | DRIP, SPRINKLER, SURFACE, OTHER | no | Declared by the farmer. |
| `efficiencyFraction` | decimal | no | From 0 to 1, not 0. `null` if unknown. |
| `efficiencyKind` | DECLARED or UNKNOWN | yes | UNKNOWN when the fraction is `null`. |
| `flowLps` | decimal | no | Flow of the plot's system, litres per second. `null` if unknown. |
| `archived` | true/false | yes | Used instead of deleting. |

**Relationship.** `farm 1 — many plot`. A plot has no owner column. Its owner is the owner of its farm.

**Unknown data.** Unknown is `null`, never 0. An efficiency of 0 would make MS4 divide by zero.

**Security.** Every read and every write first compares the token's `sub` with `farm.ownerSub`.



## MS2 Agro-Environment

Database `environment_db`. [Class diagram](Diagrams/03-agro-environment-service.svg).

## 6. Data model and ownership

MS2 owns four tables. Types are PROPOSED.

**Table `weather_snapshot`** (public grid data, no owner)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID of the row |
| `latitude`, `longitude` | decimal | yes | Place, rounded to 2 decimals (ASSUMED) so that near plots share a copy |
| `date` | local date | yes | The day, zone `Africa/Tunis` |
| `et0Mm` | decimal | no | Reference evapotranspiration of the day, mm. `null` if the provider gave none |
| `rainMm` | decimal | no | Rain of the day, mm |
| `temperatureC` | decimal | no | Mean temperature of the day |
| `dataKind` | FORECAST or ESTIMATED | yes | FORECAST for coming days. ESTIMATED for past days (the provider's model, not a station) |
| `provider` | text | yes | For example `Open-Meteo` |
| `fetchedAt` | UTC time | yes | When MS2 got it |
| `demoData` | true/false | yes | True for a saved demo file |

**Table `climate_historical_summary`** (public grid data, no owner)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `latitude`, `longitude` | decimal | yes | Place, rounded |
| `month` | 1 to 12 | yes | Calendar month |
| `et0LowMm`, `et0TypicalMm`, `et0HighMm` | decimal | yes | Monthly ET0 totals of past years (rule in chapter 10) |
| `rainLowMm`, `rainTypicalMm`, `rainHighMm` | decimal | yes | Same for rain |
| `temperatureTypicalC` | decimal | yes | Typical mean temperature of the month |
| `fromYear`, `toYear` | number | yes | Which years were used |
| `provider`, `computedAt` | text, UTC time | yes | Source and time |

**Table `soil_observation`** (private)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID |
| `plotId` | UUID | yes | The plot in MS1. Only an ID, no link between databases |
| `ownerSub` | text | yes | From the token, after MS1 said yes |
| `ph` | decimal | no | 0 to 14. `null` if unknown |
| `texture` | LIGHT, MEDIUM, HEAVY | no | Sandy, loamy, clayey in simple words. `null` if unknown |
| `observedOn` | local date | no | When the farmer saw or tested it |
| `sourceNote` | text | no | "my guess", "paper from a lab", ... |

**Table `soil_map_estimate`** (optional test, not MVP): `plotId`, `ph`, `texture`, `provider`, `fetchedAt`. Label ESTIMATED.

**Data dictionary rules**

- Unknown is `null`. Never 0. A pH of 0 would be a real, absurd value.
- A soil observation is not a certified laboratory result, even when the note says "lab".
- Honest resolution: a weather value is for a grid cell of several kilometres (about 11 to 25 km for the historical data, VERIFIED). It is not the weather on the plot.



## MS3 Crop Suitability & Seasons

Database `crop_db`. [Class diagram](Diagrams/04-crop-suitability-service.svg).

## 6. Data model and ownership

MS3 owns three tables. Types are PROPOSED.

**Table `crop_profile`** (reference data, loaded by a seed script; same for all users)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `code` | text | yes | `TOMATO`, `BELL_PEPPER` |
| `name` | text | yes | Display name |
| `plantingMonths` | list of 1–12 | yes | Months of the source row |
| `stageIniDays`, `stageDevDays`, `stageMidDays`, `stageLateDays` | number | yes | Length of the four stages |
| `kcIni`, `kcMid`, `kcEnd` | decimal | yes | Kc at start, middle, end |
| `tempOptMinC`, `tempOptMaxC`, `tempAbsMinC`, `tempAbsMaxC` | decimal | no | Temperature ranges. `null` if no source was read |
| `phAbsMin`, `phAbsMax` | decimal | no | Soil pH range. `null` if no source was read |
| `sourceKc`, `sourceStages`, `sourceEcology` | text | yes | Where each group of numbers comes from |
| `localNote` | text | no | What is not checked for Tunisia |
| `version` | number | yes | Goes up when a number changes |

**Seed values (PROPOSED; the team must re-check them on the source pages)**

| Crop | Planting months | Stages (days) | Kc start / middle / end | Temperature best / wide (°C) | Soil pH range |
|---|---|---|---|---|---|
| Tomato | April, May | 30, 40, 45, 30 = 145 | 0.60 / 1.15 / 0.80 | 20–27 / 7–35 | 5.0–7.5 |
| Bell pepper | April to June | 30, 35, 40, 20 = 125 | 0.60 / 1.05 / 0.90 | not loaded | not loaded |

Notes: FAO gives 0.70 to 0.90 for the tomato end value; 0.80 is a team choice (ASSUMED). FAO gives 25 or 30 days for the first pepper stage; 30 is a team choice (ASSUMED). The author did not open the pepper ecology sheet, so those cells stay empty.

**Table `crop_assessment`** (private)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID |
| `plotId`, `ownerSub` | UUID, text | yes | The plot (ID only) and the owner from the token |
| `cropCode`, `plantingDate` | text, local date | yes | What was assessed |
| `checks` | list | yes | For each check: name, result, reason, source |
| `profileVersion` | number | yes | Which version of the profile was used |
| `createdAt` | UTC time | yes | When |

**Table `planting`** (private)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID. MS4 and MS5 use it |
| `plotId`, `farmId`, `ownerSub` | UUID, UUID, text | yes | From MS1's access answer and the token |
| `cropCode`, `plantingDate` | text, local date | yes | The farmer's choice |
| `status` | ACTIVE, HARVESTED, ABANDONED | yes | Only forward: ACTIVE to one of the two others |
| `profileVersion` | number | yes | Version used for Kc |

**Unknown data.** A missing range in a profile is `null`. The check that needs it answers UNKNOWN.



## MS4 Water Demand Estimates

Database `water_estimate_db`. [Class diagram](Diagrams/05-water-demand-service.svg).

## 6. Data model and ownership

MS4 owns three tables. Types are PROPOSED.

**Table `week_estimate`** (this is "the plan")

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | The `planId` |
| `revision` | number | yes | 1 at first. +1 each time the same plan is computed again |
| `plantingId`, `plotId`, `farmId` | UUID | yes | IDs only, from MS3's answer |
| `ownerSub` | text | yes | From the token |
| `startDate`, `endDate` | local date | yes | 1 to 7 days |
| `areaM2` | decimal | yes | Copy of the input used |
| `efficiencyFraction` | decimal | no | Copy of the input used. `null` if not declared |
| `cropProfileVersion` | number | yes | From MS3 |
| `weatherProvider`, `weatherFetchedAt`, `weatherStale` | text, UTC time, true/false | yes | From MS2 |
| `methodVersion` | text | yes | `fao56-single-kc-v1` |
| `published` | true/false | yes | False until the event is sent |
| `createdAt` | UTC time | yes | When |

**Table `daily_estimate`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `planId`, `revision`, `date` | UUID, number, local date | yes | One row per day of a plan revision |
| `et0Mm`, `kc`, `rainMm` | decimal | yes | Inputs of the day |
| `etcMm` | decimal | yes | `kc × et0Mm`. Label ESTIMATED |
| `cropUseM3` | decimal | yes | `etcMm × areaM2 ÷ 1000`. Label ESTIMATED |
| `grossM3` | decimal | no | `cropUseM3 ÷ efficiencyFraction`. `null` if efficiency is unknown |

**Table `seasonal_estimate`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID |
| `plantingId`, `plotId`, `farmId`, `ownerSub` | — | yes | As above |
| `scenario` | LOW, TYPICAL, HIGH | yes | Which past-years value of ET0 was used |
| `month`, `et0Mm`, `meanKc`, `etcMm`, `cropUseM3`, `grossM3` | — | yes (gross: no) | One row per month. Label SCENARIO |
| `methodVersion`, `createdAt` | — | yes | As above |

**Why save the inputs?** So that anyone can compute the plan again by hand and get the same result. This is your best defense.

**Unknown data.** `grossM3 = null` when efficiency is unknown. Never use 1. Never use 0.



## MS5 Seasonal Water Budget & Supply

Database `supply_db`. [Class diagram](Diagrams/06-water-budget-service.svg).

## 6. Data model and ownership

MS5 owns seven tables. Types are PROPOSED.

**Table `water_source`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | ID |
| `farmId`, `ownerSub` | UUID, text | yes | The farm (ID only) and the owner from the token |
| `name` | text | yes | "Basin near Plot A", "Canal turn" |
| `hasStorage` | true/false | yes | True if water can be kept for later days |
| `capacityM3` | decimal | no | Size of the basin. `null` if unknown or no storage |
| `flowLps` | decimal | no | Declared flow of the supply, litres per second. `null` if unknown |

MVP rule (ASSUMED): one source per farm. The screen says: "Only the source you entered is counted."

**Table `delivery`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id`, `sourceId` | UUID | yes | ID and source |
| `expectedDate` | local date | yes | When the turn should come |
| `expectedVolumeM3` | decimal | no | `null` if unknown |
| `receivedDate` | local date | no | Empty until the farmer confirms |
| `receivedVolumeM3` | decimal | no | Declared, or computed from duration and flow, or `null` |
| `durationMin`, `flowLps` | decimal | no | What the farmer knows about the received turn |
| `volumeKind` | DECLARED, ESTIMATED, UNKNOWN | yes | How the received volume is known |

**Table `storage_reading`**: `id`, `sourceId`, `readAt` (UTC time), `volumeM3` (required), kind DECLARED.

**Table `plan_day_copy`** (from MS4's event): `planId`, `revision`, `farmId`, `plotId`, `ownerSub`, `date`, `cropUseM3`, `grossM3` (may be `null`).

**Table `recorded_use_copy`** (from MS6's event): `recordId`, `farmId`, `plotId`, `ownerSub`, `date`, `volumeM3` (may be `null`), `volumeKind`.

**Table `processed_event`**: `eventId` with a unique rule.

**Table `scenario_budget`**: `id`, `plantingId`, `farmId`, `ownerSub`, the three scenarios by month as received from MS4, `createdAt`.

**Unknown data.** An unknown volume is `null` with `UNKNOWN`. A reading typed by the farmer is DECLARED, never "measured".



## MS6 Irrigation Journal & Analytics

Database `journal_db`. [Class diagram](Diagrams/07-irrigation-journal-service.svg).

## 6. Data model and ownership

MS6 owns four tables. Types are PROPOSED.

**Table `irrigation_record`**

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id` | UUID | yes | The `recordId` |
| `plotId`, `farmId`, `ownerSub` | UUID, UUID, text | yes | From MS1's access answer and the token |
| `date` | local date | yes | Day of the irrigation, zone `Africa/Tunis` |
| `volumeM3` | decimal | no | `null` if unknown |
| `durationMin`, `flowLps` | decimal | no | What the farmer knows |
| `volumeKind` | DECLARED, ESTIMATED, UNKNOWN | yes | How the volume is known (rule in chapter 10) |
| `note` | text | no | Free words: "pressure was low" |
| `published` | true/false | yes | False until the event is sent |
| `createdAt` | UTC time | yes | When |

MVP rule (ASSUMED): a record is not edited after saving. A mistake is corrected by a new record with a note.

**Table `plan_day_copy`** (from MS4's event): `planId`, `revision`, `plotId`, `farmId`, `ownerSub`, `date`, `cropUseM3`, `grossM3` (may be `null`).

**Table `processed_event`**: `eventId` with a unique rule.

**Table `leaf_check`** (only if the photo feature is approved)

| Field | Type | Required | Meaning |
|---|---|---|---|
| `id`, `plotId`, `ownerSub` | UUID, UUID, text | yes | Who asked, for which plot |
| `cropCode` | text | yes | The crop the farmer says is on the photo |
| `status` | CLASSIFIED, UNCERTAIN, UNSUPPORTED_CROP, INVALID_IMAGE | yes | From the Python service |
| `topClass`, `confidence` | text, decimal | no | Only when CLASSIFIED |
| `modelName`, `modelVersion` | text | yes | Which model answered |
| `createdAt` | UTC time | yes | When |

The image itself is **not** stored in the MVP.

**Unknown data.** Unknown volume is `null` with `UNKNOWN`. A day without a record has no row; it is not a record of 0.



## UML conventions

entity means proposed persistent row; projection means a local event-derived table; optional_entity requires scope approval; value means embedded structured content; calculated_DTO is computed output without a table. The suffix _optional means nullable, and _unique marks an intended unique key. Those suffixes are UML annotations and are not JSON field renames. Decimal maps to BigDecimal for future Java values. No inheritance is proposed. Solid entity relationships show local database ownership. Dashed arrows show response or calculation dependencies. Independent classes with shared external plot IDs have no local foreign-key relationship.

Farm to Plot is 1 to 0..*. CropProfile to CropAssessment and Planting is 1 to 0..*. CropAssessment embeds exactly 3 CheckResult values for the three handbook-defined checks. WeekEstimate owns 1..7 DailyEstimate rows per revision. WaterSource links to 0..* Delivery and StorageReading rows. Crop profile version pinning is required, but historical profile storage needs a decision before coding. Compound keys and event-copy revision ties also need decisions. See REFERENCE-DECISIONS.md.

## Response and calculation connections

Solid relationships retain the existing entity associations, compositions and multiplicities. Dashed arrows are UML dependencies. EnvironmentContext is a response DTO for the already proposed environment endpoint; it assembles weather, historical climate, private soil and optional map data. SupplyStatus is the calculated response already described by the supply-status contract; it uses source, deliveries, storage readings, daily plans and recorded-use copies. DayComparison uses plan-day copies and irrigation records for the same plot/day.

The two response-class names make those existing contract representations explicit in UML. They add no persistent entity, endpoint or executable class. Only their existing plotId/farmId identifiers are shown; response content is represented through the dependency arrows and documented contracts. Dashed dependencies carry no ownership multiplicity. ProcessedEvent remains a separate technical idempotency ledger. ScenarioBudget and optional LeafCheck retain their separate purposes. There is no documented association to invent between these records and unrelated entities.
