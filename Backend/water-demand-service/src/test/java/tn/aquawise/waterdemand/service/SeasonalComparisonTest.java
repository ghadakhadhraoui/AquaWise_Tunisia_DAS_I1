package tn.aquawise.waterdemand.service;

import org.junit.jupiter.api.Test;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse.SavedSeasonInputs;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse.SeasonScenarioMonth;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse.SeasonScenarioResult;
import tn.aquawise.waterdemand.dto.response.SeasonComparisonResponse;
import tn.aquawise.waterdemand.dto.response.SeasonComparisonResponse.SeasonInputChange;
import tn.aquawise.waterdemand.exception.ApiException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The rules of the comparison, with hand-checked numbers. */
class SeasonalComparisonTest {
    private static final UUID PLOT = UUID.randomUUID(), PLANTING = UUID.randomUUID();
    private static final String METHOD = "fao56-single-kc-v1";

    @Test
    void efficiencyFrom90To80ChangesOnlyTheGrossVolume() {
        // Crop use 900 m³: 900 / 0.9 = 1000 and 900 / 0.8 = 1125, so +125 m³ and +12.5 %.
        var result = SeasonalComparison.compare(
                estimate("0.90", month("2027-07", 31, "186", "900", "1000")),
                estimate("0.8", month("2027-07", 31, "186", "900", "1125")));
        assertThat(result.changedInputs()).containsExactly(new SeasonInputChange("efficiencyFraction", "0.9", "0.8"));
        assertThat(result.scenarios()).extracting(SeasonComparisonResponse.SeasonScenarioComparison::scenario)
                .containsExactly(SeasonScenario.LOW, SeasonScenario.TYPICAL, SeasonScenario.HIGH);
        assertThat(result.scenarios()).allSatisfy(scenario -> {
            assertThat(scenario.cropUseM3().change()).isEqualByComparingTo("0");
            assertThat(scenario.cropUseM3().changePercent()).isEqualByComparingTo("0");
            assertThat(scenario.grossM3().change()).isEqualByComparingTo("125");
            assertThat(scenario.grossM3().changePercent()).isEqualByComparingTo("12.5");
            assertThat(scenario.months()).singleElement()
                    .satisfies(month -> assertThat(month.changedInputs()).isEmpty());
        });
        assertThat(result.notes()).anyMatch(note -> note.contains("does not measure how much each one contributed"));
    }

    @Test
    void differentRangesCountOnlyTheSharedCalendarMonths() {
        var result = SeasonalComparison.compare(
                estimate("0.9", month("2027-06", 30, "170", "500", "555"), month("2027-07", 31, "186", "900", "1000")),
                estimate("0.9", month("2028-07", 20, "190", "450", "500"), month("2028-08", 10, "180", "100", "111")));
        assertThat(result.monthsOnlyInFirst()).containsExactly("2027-06");
        assertThat(result.monthsOnlyInSecond()).containsExactly("2028-08");
        var typical = result.scenarios().get(1);
        assertThat(typical.months()).singleElement().satisfies(month -> {
            assertThat(month.firstMonth()).isEqualTo("2027-07");
            assertThat(month.secondMonth()).isEqualTo("2028-07");
            assertThat(month.changedInputs()).containsExactly(new SeasonInputChange("seasonDays", "31", "20"),
                    new SeasonInputChange("pastMonthEt0Mm", "186", "190"));
        });
        assertThat(typical.cropUseM3().first()).isEqualByComparingTo("900");
        assertThat(typical.cropUseM3().second()).isEqualByComparingTo("450");
        assertThat(typical.cropUseM3().changePercent()).isEqualByComparingTo("-50");
    }

    @Test
    void anUnknownGrossVolumeStaysNullAndTheCropUseIsStillCompared() {
        var result = SeasonalComparison.compare(
                estimate(null, month("2027-07", 31, "186", "900", null)),
                estimate("0.9", month("2027-07", 31, "186", "990", "1100")));
        var typical = result.scenarios().get(1);
        assertThat(typical.grossM3().first()).isNull();
        assertThat(typical.grossM3().second()).isEqualByComparingTo("1100");
        assertThat(typical.grossM3().change()).isNull();
        assertThat(typical.grossM3().changePercent()).isNull();
        assertThat(typical.cropUseM3().change()).isEqualByComparingTo("90");
        assertThat(result.changedInputs()).containsExactly(new SeasonInputChange("efficiencyFraction", null, "0.9"));
        assertThat(result.notes()).anyMatch(note -> note.contains("gross difference is unknown"));
    }

    @Test
    void aZeroFirstValueGivesNoPercentageInsteadOfADivisionByZero() {
        var difference = SeasonalComparison.difference(BigDecimal.ZERO, new BigDecimal("12"));
        assertThat(difference.change()).isEqualByComparingTo("12");
        assertThat(difference.changePercent()).isNull();
    }

    @Test
    void incompatibleEstimatesAreRefusedWithTheReason() {
        var july = month("2027-07", 31, "186", "900", "1000");
        var first = estimate("0.9", july);
        refused(first, estimate(UUID.randomUUID(), METHOD, false, "0.9", july), "different plots");
        refused(first, estimate(PLOT, "other-method-v2", false, "0.9", july), "different calculation methods");
        refused(first, estimate(PLOT, METHOD, true, "0.9", july), "demonstration");
        refused(first, estimate("0.9", month("2027-09", 30, "186", "900", "1000")), "no calendar month in common");
    }

    private static void refused(SavedSeasonResponse first, SavedSeasonResponse second, String reason) {
        assertThatThrownBy(() -> SeasonalComparison.compare(first, second)).isInstanceOf(ApiException.class)
                .hasMessageContaining(reason)
                .satisfies(error -> assertThat(((ApiException) error).getError().code()).isEqualTo("ESTIMATES_NOT_COMPARABLE"));
    }

    private static SavedSeasonResponse estimate(String efficiency, SeasonScenarioMonth... months) {
        return estimate(PLOT, METHOD, false, efficiency, months);
    }

    private static SavedSeasonResponse estimate(UUID plot, String method, boolean demo, String efficiency,
                                                SeasonScenarioMonth... months) {
        var inputs = new SavedSeasonInputs("TOMATO", 1, "FAO-56", LocalDate.of(2027, 4, 1), LocalDate.of(2027, 8, 23),
                new BigDecimal("5000"), decimal(efficiency), efficiency == null ? "UNKNOWN" : "DECLARED",
                new BigDecimal("35.68"), new BigDecimal("10.1"), "Open-Meteo archive", 2016, 2025, Instant.EPOCH);
        var scenarios = Arrays.stream(SeasonScenario.values())
                .map(scenario -> new SeasonScenarioResult(scenario, List.of(months), null)).toList();
        return new SavedSeasonResponse(UUID.randomUUID(), null, PLANTING, plot, UUID.randomUUID(), "2027-06", 3, method,
                "SCENARIO", demo, Instant.EPOCH, inputs, scenarios, List.of());
    }

    private static SeasonScenarioMonth month(String month, int seasonDays, String pastEt0, String cropUse, String gross) {
        return new SeasonScenarioMonth(month, 31, seasonDays, decimal(pastEt0), decimal(pastEt0), new BigDecimal("1.15"),
                new BigDecimal("180"), decimal(cropUse), decimal(gross));
    }

    private static BigDecimal decimal(String value) { return value == null ? null : new BigDecimal(value); }
}
