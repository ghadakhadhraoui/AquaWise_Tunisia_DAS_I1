# ms4-irrigation-service

Estimates, recommendations, resource checks, schedules and task execution state. Planned store `mysql_irrigation`.

All routes are proposed. Apply the [shared contract rules](README.md).

| Method | URI | Purpose | Request fields | Response fields | Success | Additional errors | Access |
| --- | --- | --- | --- | --- | --- | --- | --- |
| POST | /api/v1/fields/{fieldId}/irrigation-estimates | Produce an estimate | forDate | estimateId, estimatedM3, expiresAt, constraintChecks[] | 201 | 400, 404, 422, 503 | Owner or manager |
| POST | /api/v1/fields/{fieldId}/irrigation-schedules | Approve a schedule | estimateId, startsAt | scheduleId, taskId, startsAt, plannedM3, status | 201 | 400, 404, 409, 422, 503 | Owner or manager |
| PATCH | /api/v1/irrigation-tasks/{taskId} | Update task status and submit measured consumption on completion | status, actualM3 (required for COMPLETED), Idempotency-Key header | taskId, status, actualM3, completedAt | 200 | 400, 404, 409, 503 | Owner, manager or assigned worker |
| GET | /internal/v1/irrigation-tasks/{taskId}/scope | Confirm task and farm association | None | taskId, farmId, status | 200 | 404, 503 | Common |

## Dependencies and failures

MS4 reads Common for access and MS1, MS2 and MS3 for current inputs. Reject estimates on a missing/stale required input, and recheck the latest resources before scheduling. MS4 writes task completion and its outbox record in one MySQL transaction.
