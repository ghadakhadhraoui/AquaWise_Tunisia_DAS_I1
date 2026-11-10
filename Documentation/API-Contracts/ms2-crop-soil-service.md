# ms2-crop-soil-service

Crops, planting seasons, growth stages, soil and crop water parameters. Planned store `mysql_cropsoil`.

All routes are proposed. Apply the [shared contract rules](README.md).

| Method | URI | Purpose | Request fields | Response fields | Success | Additional errors | Access |
| --- | --- | --- | --- | --- | --- | --- | --- |
| POST | /api/v1/fields/{fieldId}/seasons | Record planting season | cropId, plantingDate | seasonId, fieldId, cropId, plantingDate | 201 | 400, 404, 409, 503 | Owner or manager |
| PUT | /api/v1/fields/{fieldId}/soil | Set soil profile | soilType, waterHoldingCapacityMm | fieldId, soilType, waterHoldingCapacityMm | 200 | 400, 404, 503 | Owner, manager or assigned advisor |
| GET | /internal/v1/fields/{fieldId}/crop-soil | Read active season and soil inputs | forDate | seasonId, growthStage, cropCoefficient, soilType, waterHoldingCapacityMm | 200 | 400, 404, 503 | MS4 |

## Dependencies and failures

MS2 reads MS1 field scope and checks permissions with Common before writes. If either is unavailable, return 503 without writing.
