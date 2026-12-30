package tn.aquawise.waterdemand.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** A saved seasonal estimate: its inputs and the three scenarios. Depths are in mm, volumes in m³, area in m². */
public record SavedSeasonResponse(
        UUID id,
        @Schema(nullable = true) String label,
        UUID plantingId, UUID plotId, UUID farmId,
        @Schema(description = "First requested month.", example = "2027-07") String fromMonth,
        @Schema(description = "Requested number of months.", example = "3") int months,
        @Schema(example = "fao56-single-kc-v1") String methodVersion,
        @Schema(description = "SCENARIO: built from past years, not a prediction.", example = "SCENARIO") String resultKind,
        @Schema(description = "True when at least one provider answered with demonstration data.") boolean demoData,
        @Schema(description = "When this estimate was calculated and first saved (UTC).") Instant createdAt,
        SavedSeasonInputs inputs,
        @Schema(description = "Always LOW, TYPICAL and HIGH, in this order.") List<SeasonScenarioResult> scenarios,
        List<String> limits) {

    /** The data received from MS3, MS1 and MS2. Together with the months, enough to do the calculation again. */
    public record SavedSeasonInputs(
            String cropCode, int cropProfileVersion,
            @Schema(example = "FAO-56 Table 11 and FAO-56 Table 12") String kcSource,
            LocalDate seasonFirstDay, LocalDate seasonLastDay,
            @Schema(description = "Plot area (m²).", example = "5000") BigDecimal areaM2,
            @Schema(description = "Irrigation efficiency (0 to 1). Null when unknown.", nullable = true, example = "0.9")
            BigDecimal efficiencyFraction,
            @Schema(description = "DECLARED or UNKNOWN.") String efficiencyKind,
            BigDecimal latitude, BigDecimal longitude,
            @Schema(example = "Open-Meteo archive") String climateProvider,
            @Schema(example = "2016") int climateFromYear, @Schema(example = "2025") int climateToYear,
            @Schema(description = "When MS2 calculated this climate summary (UTC).") Instant climateComputedAt) {}

    public record SeasonScenarioResult(SeasonScenario scenario, List<SeasonScenarioMonth> months, SeasonTotals totals) {}

    public record SeasonScenarioMonth(
            @Schema(example = "2027-07") String month,
            @Schema(example = "31") int daysInMonth,
            @Schema(description = "Days of this month with the crop in the field.", example = "31") int seasonDays,
            @Schema(description = "Past ET0 total of the whole month (mm), from MS2.", example = "186") BigDecimal pastMonthEt0Mm,
            @Schema(description = "pastMonthEt0Mm × seasonDays / daysInMonth (mm).", example = "186") BigDecimal et0Mm,
            @Schema(description = "Mean of the daily Kc of the season days.", example = "1.15") BigDecimal meanKc,
            @Schema(description = "et0Mm × meanKc (mm).", example = "213.9") BigDecimal etcMm,
            @Schema(description = "etcMm × areaM2 / 1000 (m³).", example = "1069.5") BigDecimal cropUseM3,
            @Schema(description = "cropUseM3 / efficiency (m³). Null when the efficiency is unknown.", nullable = true,
                    example = "1188.333333333333") BigDecimal grossM3) {}

    public record SeasonTotals(
            BigDecimal etcMm, BigDecimal cropUseM3, @Schema(nullable = true) BigDecimal grossM3,
            @Schema(description = "SCENARIO or UNKNOWN.") String grossKind) {}
}
