# MS5 – Smart Irrigation Planning

Project directory smart-irrigation-service. Planned Session 4 contract. See [shared rules](README.md) and [data model](../DATA-MODEL.md).

| Method | URI | Purpose | Request fields | Response fields | Success | Additional errors | Permission |
| --- | --- | --- | --- | --- | --- | --- | --- |
| POST | /api/v1/fields/{fieldId}/irrigation-estimates | Produce WaterRequirement | plannedDate, irrigationSystemId | WaterRequirement | 201 | 400, 404, 422, 503 | OWNER or MANAGER |
| POST | /api/v1/fields/{fieldId}/irrigation-plans | Create IrrigationPlan | waterRequirementId, plannedVolumeM3, priority | IrrigationPlan, constraintChecks[IrrigationConstraint] | 201 | 400, 404, 409, 422, 503 | OWNER or MANAGER |
| POST | /api/v1/irrigation-plans/{planId}/approve | Approve after current checks | None | IrrigationPlan, constraintChecks[IrrigationConstraint] | 200 | 404, 409, 422, 503 | OWNER or MANAGER |
| POST | /api/v1/fields/{fieldId}/irrigation-schedules | Schedule approved volume | planId, irrigationSystemId, scheduledStart, scheduledEnd, plannedVolumeM3; Idempotency-Key header | IrrigationSchedule, taskId, executionStatus=PENDING | 201 | 400, 404, 409, 422, 503 | OWNER or MANAGER |
| PATCH | /api/v1/irrigation-tasks/{taskId} | Start or complete task | executionStatus, measuredVolumeM3?, measurementMethod?; Idempotency-Key header | IrrigationTask | 200 | 400, 404, 409, 503 | OWNER, MANAGER or assigned WORKER |
| GET | /internal/v1/irrigation-tasks/{taskId}/scope | Verify task and farm | None | taskId, farmId, executionStatus | 200 | 404, 503 | MS1 |

## Dependencies and validation

MS5 reads MS2 for field and current equipment context, MS1 for permission, MS3 for agronomy and MS4 for weather. WaterRequirement stores field area, soilInputSnapshot and input IDs for audit. A plan uses one requirement. Approval and scheduling refresh required inputs and checks. Scheduling requires APPROVED, matching field/system, fresh availability and remaining plan volume. Serialize conflicting source/system reservations inside MS5. One schedule creates one task. Completion and outbox insertion are atomic. The calculation method awaits approval.

Named response entities use the attributes in DATA-MODEL.md. A ? marks an optional field. IDs and audit timestamps are server-generated. UUID references are checked against authoritative scope. Internal unavailability returns 503. Public APIs also apply the shared 401/403 rules. All business operations are planned.

Transitions are PENDING → RUNNING → COMPLETED and PENDING/RUNNING → CANCELLED. measuredVolumeM3 and measurementMethod are required for completion; server timestamps set actualStart/actualEnd. The same idempotency key and body return the original response. Conflicting reuse or completion returns 409. Reopening a completed task requires a future correction design.

The initial planning model uses one normalized daily WeatherForecast for the selected local day. sourceForecastId identifies that full interval. Missing full-day coverage blocks a requirement. Supporting several source intervals would require a later collection of forecast references. This is a proposed simplification.
