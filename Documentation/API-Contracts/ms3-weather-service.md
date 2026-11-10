# ms3-weather-service

Forecasts and observations, rainfall, provenance and freshness. Planned store `mysql_weather`.

All routes are proposed. Apply the [shared contract rules](README.md).

| Method | URI | Purpose | Request fields | Response fields | Success | Additional errors | Access |
| --- | --- | --- | --- | --- | --- | --- | --- |
| GET | /api/v1/farms/{farmId}/weather/forecast | Read weather for a farm | fieldId, from, to | fieldId, provider, issuedAt, periods[{validAt,rainfallMm,referenceEtMm}] | 200 | 400, 404, 503 | Farm member |
| GET | /api/v1/farms/{farmId}/weather/observations | Read observed rainfall | fieldId, from, to | fieldId, provider, observations[{observedAt,rainfallMm}] | 200 | 400, 404, 503 | Farm member |
| GET | /internal/v1/weather/forecast | Read forecast by location | latitude, longitude, from, to | provider, issuedAt, periods[{validAt,rainfallMm,referenceEtMm}] | 200 | 400, 503 | MS4 |

## Dependencies and failures

MS3 checks farm access with Common and resolves coordinates and field ownership with MS1. A provider outage allows a cached forecast only within the agreed freshness window. Otherwise return 503.
