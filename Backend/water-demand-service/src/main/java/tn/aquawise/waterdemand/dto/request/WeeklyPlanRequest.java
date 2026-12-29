package tn.aquawise.waterdemand.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

/** Body of POST /api/v1/water-estimates/week. The owner comes from the token, never from the body. */
public record WeeklyPlanRequest(
        @Schema(description = "MS3 planting identifier.", requiredMode = Schema.RequiredMode.REQUIRED,
                example = "7b0c0000-0000-4000-8000-000000000012")
        UUID plantingId,
        @Schema(description = "First day of the plan (ISO date).", requiredMode = Schema.RequiredMode.REQUIRED,
                example = "2027-07-05")
        LocalDate startDate,
        @Schema(description = "Number of days, from 1 to 7.", requiredMode = Schema.RequiredMode.REQUIRED,
                minimum = "1", maximum = "7", example = "7")
        Integer days) {}
