package tn.aquawise.waterdemand.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Two saved seasonal estimates of the same plot, side by side. Every change is second minus first. */
public record SeasonComparisonResponse(
        UUID firstId, UUID secondId,
        @Schema(description = "Every input that is not the same. Facts only: not a proof of what caused a difference.")
        List<SeasonInputChange> changedInputs,
        @Schema(description = "LOW, TYPICAL and HIGH, only for the months that both estimates have.")
        List<SeasonScenarioComparison> scenarios,
        @Schema(description = "Months left out because the second estimate does not have them.") List<String> monthsOnlyInFirst,
        @Schema(description = "Months left out because the first estimate does not have them.") List<String> monthsOnlyInSecond,
        List<String> notes) {

    /** A null value means unknown. */
    public record SeasonInputChange(
            @Schema(example = "efficiencyFraction") String field,
            @Schema(nullable = true, example = "0.9") String first,
            @Schema(nullable = true, example = "0.8") String second) {}

    public record SeasonScenarioComparison(SeasonScenario scenario, List<SeasonMonthComparison> months,
                                           SeasonDifference etcMm, SeasonDifference cropUseM3, SeasonDifference grossM3) {}

    /** The same calendar month in both estimates: July 2027 can face July 2028. */
    public record SeasonMonthComparison(
            @Schema(example = "2027-07") String firstMonth, @Schema(example = "2028-07") String secondMonth,
            @Schema(description = "Changes of seasonDays, pastMonthEt0Mm or meanKc.") List<SeasonInputChange> changedInputs,
            SeasonDifference etcMm, SeasonDifference cropUseM3, SeasonDifference grossM3) {}

    public record SeasonDifference(
            @Schema(nullable = true) BigDecimal first, @Schema(nullable = true) BigDecimal second,
            @Schema(description = "second − first. Null when one value is unknown.", nullable = true) BigDecimal change,
            @Schema(description = "change / first × 100. Null when unknown or when first is 0.", nullable = true)
            BigDecimal changePercent) {}
}
