# MS6 – Water Consumption & Analytics

Project directory water-consumption-analytics-service. Planned Session 4 contract. See [shared rules](README.md) and [data model](../DATA-MODEL.md).

| Method | URI | Purpose | Request fields | Response fields | Success | Additional errors | Permission |
| --- | --- | --- | --- | --- | --- | --- | --- |
| GET | /api/v1/farms/{farmId}/water-consumption | Read consumption projections | periodStart, periodEnd, fieldId?, cursor? | items[WaterConsumptionRecord], nextCursor | 200 | 400, 503 | OWNER, MANAGER or ADVISOR |
| PUT | /api/v1/farms/{farmId}/water-budgets/{budgetId} | Set advisory budget | fieldId?, periodStart, periodEnd, allocatedVolumeM3 | WaterBudget | 200 | 400, 409, 503 | OWNER or MANAGER |
| GET | /api/v1/farms/{farmId}/water-analytics | Read computed reports | periodStart, periodEnd, fieldId? | summary[ConsumptionSummary], variance[EfficiencyReport], matchingBudget?, totalCostTnd?, unpricedVolumeM3, generatedAt | 200 | 400, 503 | OWNER, MANAGER or ADVISOR |
| PUT | /api/v1/water-consumption/{recordId}/cost | Price a recorded volume | tariffPerM3, tariffSource, tariffEffectiveDate | WaterCostRecord | 200 | 400, 404, 409, 503 | OWNER or MANAGER |

## Dependencies and validation

MS6 checks MS1 access before farm reads. WaterConsumptionRecord is created only from the MS5 event. ConsumptionSummary and EfficiencyReport are computed DTOs. WaterBudget is advisory for reports. MS5 hard resource checks use MS2 inventory. WaterCostRecord preserves tariff provenance. The authority and rounding policy for user-entered tariffs need review.

Named response entities use the attributes in DATA-MODEL.md. A ? marks an optional field. IDs and audit timestamps are server-generated. UUID references are checked against authoritative scope. Internal unavailability returns 503. Public APIs also apply the shared 401/403 rules. All business operations are planned.

A field-specific budget first resolves field scope through MS2 and verifies that its farmId matches the authorized farm. Return 404 for a missing target and 503 for an unavailable scope service. dataCoveragePercent is null when recordCount is zero.
