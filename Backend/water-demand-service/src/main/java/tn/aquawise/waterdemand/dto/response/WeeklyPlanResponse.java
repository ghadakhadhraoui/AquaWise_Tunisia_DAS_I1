package tn.aquawise.waterdemand.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** One revision of a weekly water plan. Depths are in mm, volumes in m³, area in m². */
public record WeeklyPlanResponse(
        @Schema(description = "Plan identifier. It stays the same for every revision.") UUID planId,
        @Schema(description = "1 for the first calculation, then 2, 3, ...", example = "1") int revision,
        UUID plantingId, UUID plotId, UUID farmId,
        @Schema(example = "fao56-single-kc-v1") String methodVersion,
        Inputs inputs, List<Day> days, Totals totals,
        @Schema(example = "ESTIMATED") String resultKind,
        List<String> limits,
        @Schema(description = "True when a provider answered with demonstration data.") boolean demoData) {

    /** The data received from MS1, MS2 and MS3 for this revision. */
    public record Inputs(
            @Schema(description = "Plot area (m²).", example = "5000") BigDecimal areaM2,
            @Schema(description = "Irrigation efficiency (0 to 1). Null when MS1 does not know it.", nullable = true,
                    example = "0.9") BigDecimal efficiencyFraction,
            @Schema(description = "DECLARED or UNKNOWN.") String efficiencyKind,
            String cropCode, int cropProfileVersion,
            String weatherProvider, Instant weatherFetchedAt, boolean weatherStale,
            @Schema(example = "FORECAST") String weatherKind) {}

    public record Day(
            LocalDate date,
            @Schema(description = "Reference evapotranspiration (mm/day).", example = "6") BigDecimal et0Mm,
            @Schema(description = "Crop coefficient (no unit).", example = "1.15") BigDecimal kc,
            @Schema(description = "Forecast rain (mm). Shown, not subtracted.", example = "10") BigDecimal rainMm,
            @Schema(description = "Crop evapotranspiration ETc = ET0 × Kc (mm).", example = "6.9") BigDecimal etcMm,
            @Schema(description = "Crop water use = ETc × area / 1000 (m³).", example = "34.5") BigDecimal cropUseM3,
            @Schema(description = "Gross water = crop use / efficiency (m³). Null when the efficiency is unknown.",
                    nullable = true, example = "38.333333333333333333333333333333") BigDecimal grossM3,
            @Schema(description = "ESTIMATED or UNKNOWN.") String grossKind) {}

    public record Totals(
            BigDecimal etcMm, BigDecimal cropUseM3,
            @Schema(nullable = true) BigDecimal grossM3,
            BigDecimal forecastRainMm,
            String grossKind) {}
}
