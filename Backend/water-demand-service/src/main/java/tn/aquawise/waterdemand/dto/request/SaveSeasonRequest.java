package tn.aquawise.waterdemand.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.YearMonth;
import java.util.UUID;

/** Body of POST /api/v1/water-estimates/season. Any other field (owner, results, climate) is ignored. */
public record SaveSeasonRequest(
        @Schema(description = "MS3 planting identifier.", requiredMode = Schema.RequiredMode.REQUIRED,
                example = "7b0c0000-0000-4000-8000-000000000012")
        UUID plantingId,
        @Schema(description = "First month of the period (yyyy-MM).", requiredMode = Schema.RequiredMode.REQUIRED,
                type = "string", example = "2027-07")
        YearMonth fromMonth,
        @Schema(description = "Number of months, from 1 to 12.", requiredMode = Schema.RequiredMode.REQUIRED,
                minimum = "1", maximum = "12", example = "3")
        Integer months,
        @Schema(description = "Optional name chosen by the farmer.", nullable = true, maxLength = 100,
                example = "Tomato before the new drip lines")
        String label) {}
