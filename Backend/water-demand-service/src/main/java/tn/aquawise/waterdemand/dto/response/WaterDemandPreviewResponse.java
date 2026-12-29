package tn.aquawise.waterdemand.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/** Answer of GET /api/v1/water-estimates/preview. */
public record WaterDemandPreviewResponse(
        @Schema(description = "Crop evapotranspiration as water depth for the estimated day (mm).",
                example = "6.9", requiredMode = Schema.RequiredMode.REQUIRED)
        double etcMm,
        @Schema(description = "Crop water use over the plot for the estimated day (m³).",
                example = "34.5", requiredMode = Schema.RequiredMode.REQUIRED)
        double cropUseM3,
        @Schema(description = "Gross water volume for the estimated day after accounting for irrigation efficiency (m³).",
                example = "38.333333333333336", requiredMode = Schema.RequiredMode.REQUIRED)
        double grossM3) {}
