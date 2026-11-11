# MS4 – Weather & Climate Intelligence

Project directory weather-climate-service. Planned Session 4 contract. See [shared rules](README.md) and [data model](../DATA-MODEL.md).

| Method | URI | Purpose | Request fields | Response fields | Success | Additional errors | Permission |
| --- | --- | --- | --- | --- | --- | --- | --- |
| GET | /api/v1/farms/{farmId}/weather/forecast | Read forecasts | fieldId, from, to | providerId, locationId, forecasts[WeatherForecast] | 200 | 400, 404, 503 | Farm member |
| GET | /api/v1/farms/{farmId}/weather/observations | Read observations | fieldId, from, to | providerId, locationId, observations[WeatherObservation] | 200 | 400, 404, 503 | Farm member |
| GET | /api/v1/farms/{farmId}/weather/alerts | Read active alerts | fieldId, at? | items[ClimateAlert] | 200 | 400, 404, 503 | Farm member |
| GET | /internal/v1/weather/forecast | Read forecast by coordinates | latitude, longitude, from, to | providerId, locationId, forecasts[WeatherForecast] | 200 | 400, 503 | MS5 |

## Dependencies and validation

MS4 resolves field scope in MS2 and checks MS1. WeatherProvider configuration is restricted operational configuration. The adapter creates or reuses WeatherLocation and imports source observations, forecasts and alerts. Each forecast includes forecastId, issue time, explicit interval and quality status. Return 503 if accepted fresh coverage is unavailable.

Named response entities use the attributes in DATA-MODEL.md. A ? marks an optional field. IDs and audit timestamps are server-generated. UUID references are checked against authoritative scope. Internal unavailability returns 503. Public APIs also apply the shared 401/403 rules. All business operations are planned.

Forecast precipitation and ET are totals over [forecastTime, validUntil). Observation daily totals use the location time zone. Missing metrics remain null. Missing ET or rainfall and unacceptable quality block planning.

Observation ET is a provider-derived reference value based on observed weather. Keep that provenance. It is not a direct water-consumption measurement.
