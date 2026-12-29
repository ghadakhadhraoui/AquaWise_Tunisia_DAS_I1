package tn.aquawise.waterdemand.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.LocalDate;
import java.util.UUID;

/** Body of POST /api/v1/water-plans: one day for one plot. Without et0, MS4 asks MS2 for the forecast. */
public record WaterPlanRequest(
        @Schema(description = "MS1 plot identifier.", example = "c41d0000-0000-4000-8000-000000000007")
        @NotNull UUID plotId,
        @Schema(description = "Day of the plan (ISO date).", example = "2027-07-05")
        @NotNull LocalDate date,
        @Schema(description = "Reference evapotranspiration in mm/day, 0 to 100. Leave null to use the MS2 forecast.",
                example = "6.0", nullable = true)
        @PositiveOrZero @Max(100) Double et0,
        @Schema(description = "Crop coefficient Kc (no unit), greater than 0 and at most 10.", example = "1.15")
        @Positive @Max(10) double kc,
        @Schema(description = "Irrigation efficiency as a fraction, 0.01 to 1. Enter 0.9 for 90%.", example = "0.9")
        @DecimalMin("0.01") @Max(1) double efficiency) {}
