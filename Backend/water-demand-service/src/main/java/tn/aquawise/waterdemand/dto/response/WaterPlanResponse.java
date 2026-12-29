package tn.aquawise.waterdemand.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

/** Answer of POST /api/v1/water-plans. Same JSON fields as the saved entity. */
public record WaterPlanResponse(
        UUID id,
        UUID plotId,
        LocalDate date,
        @Schema(description = "Crop water use (m³).", example = "34.5") double cropUseM3,
        @Schema(description = "Gross water after irrigation efficiency (m³).", example = "38.33") double grossM3,
        @Schema(description = "ET0 used (mm/day).", example = "6.0") Double et0Mm,
        @Schema(description = "MANUAL, or the weather provider used by MS2.", example = "MANUAL") String et0Source,
        @Schema(nullable = true) Boolean staleWeather,
        @Schema(nullable = true) Boolean demoWeather) {}
