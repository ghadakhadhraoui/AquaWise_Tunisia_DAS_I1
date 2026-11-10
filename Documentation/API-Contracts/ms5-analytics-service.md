# ms5-analytics-service

Actual consumption, planned-versus-actual summaries and cost reporting. Planned store `mongo_analytics`.

All routes are proposed. Apply the [shared contract rules](README.md).

| Method | URI | Purpose | Request fields | Response fields | Success | Additional errors | Access |
| --- | --- | --- | --- | --- | --- | --- | --- |
| GET | /api/v1/farms/{farmId}/water-consumption | Read paged actual usage records | from, to, cursor (optional) | items[{taskId,fieldId,plannedM3,actualM3,occurredAt}], nextCursor | 200 | 400, 503 | Owner, manager or assigned advisor |
| GET | /api/v1/farms/{farmId}/water-analytics | Summarize processed records by farm and time range | from, to | totalPlannedM3, totalActualM3, varianceM3, costTnd (nullable), unpricedM3, asOf | 200 | 400, 503 | Owner, manager or assigned advisor |

## Dependencies and failures

MS5 checks Common before farm reads and consumes MS4 completion events asynchronously. Reports cover completed tasks already processed. Show `asOf` as read-model refresh time and disclose potential processing lag.
