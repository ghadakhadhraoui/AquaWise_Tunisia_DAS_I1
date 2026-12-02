package tn.aquawise.waterdemand.weekly;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record WeeklyPlan(UUID planId, int revision, UUID plantingId, UUID plotId, UUID farmId,
                         String methodVersion, Inputs inputs, List<Day> days, Totals totals,
                         String resultKind, List<String> limits, boolean demoData) {

    public record Request(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "7b0c0000-0000-4000-8000-000000000012")
            UUID plantingId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2027-07-05")
            LocalDate startDate,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "7", example = "7")
            Integer days) {}

    public record Inputs(BigDecimal areaM2,
                         @Schema(nullable = true) BigDecimal efficiencyFraction,
                         String efficiencyKind, String cropCode, int cropProfileVersion,
                         String weatherProvider, Instant weatherFetchedAt, boolean weatherStale,
                         String weatherKind) {}

    public record Day(LocalDate date, BigDecimal et0Mm, BigDecimal kc, BigDecimal rainMm, BigDecimal etcMm,
                      BigDecimal cropUseM3, @Schema(nullable = true) BigDecimal grossM3, String grossKind) {}

    public record Totals(BigDecimal etcMm, BigDecimal cropUseM3,
                         @Schema(nullable = true) BigDecimal grossM3, BigDecimal forecastRainMm,
                         String grossKind) {}

    public record Error(String code, String message, List<String> missing) {}
}
