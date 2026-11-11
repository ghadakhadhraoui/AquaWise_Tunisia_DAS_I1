# MS2 – Farm & Field Management

Project directory farm-field-service. Planned Session 4 contract. See [shared rules](README.md) and [data model](../DATA-MODEL.md).

| Method | URI | Purpose | Request fields | Response fields | Success | Additional errors | Permission |
| --- | --- | --- | --- | --- | --- | --- | --- |
| POST | /api/v1/farms | Register Farm and emit FarmRegistered | name, description?, governorate, delegation, latitude, longitude, totalAreaHa; Idempotency-Key header | farmId, ownerProvisioning=PENDING | 201 | 400, 409, 503 | Keycloak FARMER |
| POST | /api/v1/farms/{farmId}/fields | Register Field | name, fieldAreaHa, latitude, longitude | Field | 201 | 400, 404, 409, 503 | OWNER or MANAGER |
| POST | /api/v1/farms/{farmId}/water-sources | Register WaterSource | name, waterSourceType, capacityM3, availableVolumeM3, availabilityMeasuredAt | WaterSource | 201 | 400, 404, 503 | OWNER or MANAGER |
| POST | /api/v1/farms/{farmId}/pumps | Register Pump | waterSourceId, name, flowRateM3H, pumpPowerKw, operationalStatus | Pump | 201 | 400, 404, 409, 503 | OWNER or MANAGER |
| POST | /api/v1/fields/{fieldId}/irrigation-systems | Register IrrigationSystem | waterSourceId, pumpId?, irrigationMethod, flowRateM3H, irrigationEfficiencyPercent, operationalStatus | IrrigationSystem | 201 | 400, 404, 409, 503 | OWNER or MANAGER |
| GET | /internal/v1/fields/{fieldId}/irrigation-context | Read current equipment context | None | farmId, fieldId, fieldAreaHa, latitude, longitude, sources[{waterSourceId,availableVolumeM3,availabilityMeasuredAt}], systems[{irrigationSystemId,waterSourceId,pumpId?,flowRateM3H,irrigationEfficiencyPercent,operationalStatus}], updatedAt | 200 | 404, 503 | MS5 |
| GET | /internal/v1/fields/{fieldId}/scope | Resolve field scope | None | farmId, fieldId, latitude, longitude | 200 | 404, 503 | MS3, MS4 or MS6 |
| GET | /internal/v1/farms/{farmId}/scope | Confirm farm exists | None | farmId | 200 | 404, 503 | MS1 |

## Dependencies and validation

MS2 resolves scope locally and calls MS1 for current permissions. Farm creation uses the authenticated global FARMER role and saves Farm plus FarmRegistered.v1 outbox in one transaction. Access starts after MS1 creates owner membership. Reusing an idempotency key returns the same farm.

Named response entities use the attributes in DATA-MODEL.md. A ? marks an optional field. IDs and audit timestamps are server-generated. UUID references are checked against authoritative scope. Internal unavailability returns 503. Public APIs also apply the shared 401/403 rules. All business operations are planned.
