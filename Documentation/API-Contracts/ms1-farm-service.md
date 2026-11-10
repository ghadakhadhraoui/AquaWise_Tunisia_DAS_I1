# ms1-farm-service

Farm and field registry, locations, areas, water sources and equipment. Planned store `mysql_farms`.

All routes are proposed. Apply the [shared contract rules](README.md).

| Method | URI | Purpose | Request fields | Response fields | Success | Additional errors | Access |
| --- | --- | --- | --- | --- | --- | --- | --- |
| POST | /api/v1/farms | Register farm and queue owner provisioning | name, governorate, Idempotency-Key header | farmId, name, governorate, ownerProvisioning | 201 | 400, 409, 503 | Farmer |
| POST | /api/v1/farms/{farmId}/fields | Register field | areaHa, latitude, longitude | fieldId, farmId, areaHa, latitude, longitude | 201 | 400, 404, 503 | Owner or manager |
| PUT | /api/v1/farms/{farmId}/resources/{resourceId} | Set a water source or equipment record | kind, availableM3 or maxFlowM3PerHour | resourceId, kind, availableM3 or maxFlowM3PerHour | 200 | 400, 404, 503 | Owner or manager |
| GET | /internal/v1/fields/{fieldId}/irrigation-context | Read field and resource constraints | None | farmId, fieldId, areaHa, latitude, longitude, availableM3, maxFlowM3PerHour | 200 | 404, 503 | MS4 |
| GET | /internal/v1/fields/{fieldId}/scope | Resolve field ownership and location | None | farmId, fieldId, latitude, longitude | 200 | 404, 503 | MS2 or MS3 |
| GET | /internal/v1/farms/{farmId}/scope | Confirm farm exists | None | farmId | 200 | 404, 503 | Common |

## Dependencies and failures

MS1 checks farm-scoped operations with Common. Farm registration uses the authenticated farmer role and saves the farm with a durable `FarmRegistered.v1` outbox record. The initial response has `ownerProvisioning=PENDING`. A matching idempotency key returns the original result and conflicting reuse returns 409. Common consumes the event to provision the owner. The farmer can use scoped operations once that membership exists.
