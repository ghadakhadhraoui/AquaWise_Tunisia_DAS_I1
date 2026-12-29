# Final validation record | 29 December 2026

Run on the integrated Docker images with a disposable MySQL server, Keycloak realm and RabbitMQ broker. No fixture measurements were injected into the production services. All delivery and journal entries in this exercise represent test inputs.

| Check | Observed outcome |
| --- | --- |
| Root Maven suite | 213 passed, no errors, failures or skips. MS1–MS6 counts were 61, 58, 10, 47, 14 and 22. The Gateway added one. |
| Leaf service | 5 Python tests passed. See the [model evaluation](../../Backend/leaf-screening/RESULTS.md). |
| Startup | All 14 services healthy. All six business services fetched the docker profile from Config Server, registered with Eureka and returned HTTP 200 at /hello via the Gateway. |
| OpenAPI | The six live Swagger documents covered 23 public handbook operations. Internal routes remain private. |
| Database ownership | Separate MySQL logins for farm_db, environment_db, crop_db, water_estimate_db, supply_db and journal_db on one server. |
| Authentication | Same six owner-scoped GETs through port 18080. Owner 200, second farmer 403, viewer 403, anonymous 401 on all six. |
| MS1 | Browser click saved latitude 35.674310 and longitude 10.057798. API rejected 4,500 m² on a 5,000 m² farm with an existing 1,000 m² plot. Archiving hid a plot from MS2 and restoration succeeded. |
| MS2 | Live Open-Meteo forecast for seven days. ISRIC SoilGrids estimated pH 7.9 at the API test location. Temporary forecast threshold generated a notification and was disabled. The HTTP provider failure and cache tests are controlled tests. |
| MS3 | December tomato planting generated warnings for the calendar, temperature and soil. Initial Kc was 0.6. The favourable case used controlled climate and soil inputs in CropRulesTest. |
| MS4 | Daily ET₀ 1.55 mm, area 1,000 m² and efficiency 0.8 gave gross 1.1625 m³. Weekly gross demand was 12.3225 m³. |
| MS5 | 100 m³ initial + 10 m³ received − 2 m³ applied = 108 m³. Seasonal budget available. A new zero reading produced a first uncovered date of 30 December. A delivery was one day overdue. Editing an earlier record did not charge it against the new reading. |
| MS6 | Actual 2 m³, difference +0.8375 m³. Matched the journal ID to the MS5 receipt. Duration without flow retained an unknown volume. Adding 2 L/s to 10 minutes in Chrome produced 1.2 m³. |
| Broker recovery | Paused MS5. MS6 saved a journal record. The irrigation queue had one pending message and no consumers. After restart the same record ID was received by MS5 and pending dropped to zero. Duplicate delivery was tested separately in WaterSupplyTest. |
| Python outage | With Python stopped, leaf upload returned 503. The plot, catalogue and journal analytics each still returned 200. |
| Chrome | Keycloak sign-in, map tiles, coordinate persistence, plot creation, soil, assessment, planting, weekly plan, reservoir, daily plan, journal and corrections verified. Separate uploads exercised ordinary colour screening and the explicit lab mode. |

These numbers describe this run. Use [the walkthrough](Final-validation.md) to repeat it. Forecast, climate and soil values may change. The Python lab classifier did not reach the coverage gate. Field diagnosis is outside this release.
