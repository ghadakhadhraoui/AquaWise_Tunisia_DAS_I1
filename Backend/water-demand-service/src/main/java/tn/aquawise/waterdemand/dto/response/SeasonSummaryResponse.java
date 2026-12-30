package tn.aquawise.waterdemand.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** One line of the list of saved seasonal estimates. GET /season/{id} gives the inputs and the months. */
public record SeasonSummaryResponse(
        UUID id,
        @Schema(nullable = true) String label,
        UUID plantingId, UUID plotId, String cropCode,
        @Schema(example = "2027-07") String fromMonth,
        @Schema(example = "3") int months,
        int climateFromYear, int climateToYear, boolean demoData, Instant createdAt,
        @Schema(description = "Totals of the period for LOW, TYPICAL and HIGH.")
        Map<SeasonScenario, SavedSeasonResponse.SeasonTotals> totals) {}
