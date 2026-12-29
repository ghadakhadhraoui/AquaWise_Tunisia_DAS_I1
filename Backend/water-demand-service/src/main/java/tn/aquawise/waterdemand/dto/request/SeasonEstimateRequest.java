package tn.aquawise.waterdemand.dto.request;

import java.time.YearMonth;
import java.util.UUID;

/** Body of POST /internal/water-estimates/season (called by MS5). Example: fromMonth "2027-07", months 3. */
public record SeasonEstimateRequest(UUID plantingId, SeasonScenario scenario, YearMonth fromMonth, Integer months) {}
