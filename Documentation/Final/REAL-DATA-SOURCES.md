# Where every number comes from

| Kind | Example | Source | How the site shows it |
|---|---|---|---|
| **Live provider data** | Temperature now, 7-day forecast, ET₀, rain | [Open-Meteo](https://open-meteo.com), asked by MS2 | "Forecast", with the source |
| **Saved provider data** | The last forecast, when Open-Meteo does not answer | `environment_db.weather_snapshot` | "Saved forecast" (`stale: true`) |
| **Past climate** | Low, typical and high month of ten years | Open-Meteo archive, daily values 2016 to 2025 | "Past years, not a prediction", with the years |
| **Map estimate** | Soil pH, clay, sand | [SoilGrids 2.0](https://soilgrids.org), ISRIC, CC BY 4.0, 250 m grid | "Estimated, not measured" |
| **Reference value** | Kc, length of the stages | FAO-56, tables 11 and 12 | Source beside the value |
| **Typed by the farmer** | Area, efficiency, basin level, applied water | The farmer | "Declared" |
| **Calculated by us** | m³ to apply, basin projection | MS4 and MS5 | "Estimated", or "Unknown" when an input is missing |
| **Experimental model** | "Looks closest to early blight" | ConvNeXt-Tiny, see [RESULTS.md](../../Backend/leaf-screening/RESULTS.md) | "Experimental", raw score, never a probability |

There is no invented business value in the site. `demoData` in the API is `false` in this application. It is `true` only when MS2 is
started with `MS2_WEATHER_DEMO=true`, a mode for work without internet, and then every page says "Simulated".

## The ten past years

- MS2 downloads the daily values once per place, adds them up per month, and saves twelve rows: the second lowest, the middle
  and the second highest total of ten years (`ClimateService`, `ClimateHistory`).
- A month with one missing day is left out: a partial total would look too dry.
- Checked on 30 December 2026 for Kairouan: 4,016 days from 1 January 2016 to 29 December 2026, no missing value.
- **New year.** The archive needs a few days for the end of December. So the period changes from 2016–2025 to 2017–2026 on
  **6 January 2027**, and only if every day of 2026 is there. If not, the older period stays, with its own years.
- We save monthly summaries, not the ten separate years. The site therefore shows no year-by-year chart, and nothing is
  reconstructed.

## Limits

- A forecast and a grid are not measurements on the plot. Only a meter or a laboratory can measure.
- Rain is shown, not subtracted from the plan.
- FAO-56 values were not checked for Tunisian varieties.
- Demonstration records are created by `.\aquawise demo-data` through the real API. The farm is called "Demonstration farm".
  Records named "QA ..." come from the tests.
