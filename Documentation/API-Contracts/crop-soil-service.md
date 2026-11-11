# MS3 – Crop & Soil Management

Project directory crop-soil-service. Planned Session 4 contract. See [shared rules](README.md) and [data model](../DATA-MODEL.md).

| Method | URI | Purpose | Request fields | Response fields | Success | Additional errors | Permission |
| --- | --- | --- | --- | --- | --- | --- | --- |
| POST | /api/v1/crops | Register Crop | commonName, scientificName? | Crop | 201 | 400, 409 | ADVISOR or catalogue administrator |
| POST | /api/v1/crops/{cropId}/varieties | Register CropVariety | varietyName, expectedCycleDays? | CropVariety | 201 | 400, 404, 409 | Catalogue administrator |
| POST | /api/v1/crops/{cropId}/growth-stages | Register GrowthStage | stageName, sequenceNumber, cropCoefficientKc, rootDepthCm | GrowthStage | 201 | 400, 404, 409 | Catalogue administrator |
| POST | /api/v1/fields/{fieldId}/seasons | Create PlantingSeason | cropId, varietyId?, growthStageId?, soilProfileId?, plantingDate, expectedHarvestDate? | PlantingSeason | 201 | 400, 404, 409, 503 | OWNER or MANAGER |
| PUT | /api/v1/fields/{fieldId}/soil | Set active SoilProfile | soilTexture, soilDepthCm, fieldCapacityPercent, permanentWiltingPointPercent, infiltrationRateMmH, sampledAt | SoilProfile | 200 | 400, 404, 503 | OWNER, MANAGER or ADVISOR |
| POST | /api/v1/soil-profiles/{soilProfileId}/measurements | Record SoilMeasurement | moisturePercent, measurementDepthCm, measurementMethod, measuredAt, sourceReference? | SoilMeasurement | 201 | 400, 404, 503 | OWNER, MANAGER or ADVISOR |
| GET | /internal/v1/fields/{fieldId}/crop-soil | Read dated inputs | forDate | plantingSeasonId, growthStageId, cropCoefficientKc, rootDepthCm, soilProfileId, soilTexture, soilDepthCm, fieldCapacityPercent, permanentWiltingPointPercent, infiltrationRateMmH, latestMeasurement?, updatedAt | 200 | 400, 404, 503 | MS5 |

## Dependencies and validation

MS3 resolves field scope in MS2, then checks MS1 before farm writes. Crop is shared catalogue data within MS3. Catalogue administrator is a Keycloak realm role. Farm permission remains in MS1. Missing active season, stage or profile returns 404 internally; MS5 translates missing required agronomic input to 422.

Named response entities use the attributes in DATA-MODEL.md. A ? marks an optional field. IDs and audit timestamps are server-generated. UUID references are checked against authoritative scope. Internal unavailability returns 503. Public APIs also apply the shared 401/403 rules. All business operations are planned.
