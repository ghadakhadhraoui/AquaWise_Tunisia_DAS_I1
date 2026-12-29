package tn.aquawise.waterdemand.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

/** Body of PUT /api/v1/water-estimates/week/{planId}. The planting and the start date of a plan never change. */
public record WeeklyPlanUpdateRequest(
        @Schema(description = "New number of days, from 1 to 7.", requiredMode = Schema.RequiredMode.REQUIRED,
                minimum = "1", maximum = "7", example = "5")
        Integer days) {}
