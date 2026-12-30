package tn.aquawise.waterdemand.service;

import tn.aquawise.waterdemand.dto.request.SeasonScenario;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse.SavedSeasonInputs;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse.SeasonScenarioMonth;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse.SeasonScenarioResult;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse.SeasonTotals;
import tn.aquawise.waterdemand.dto.response.SeasonSummaryResponse;
import tn.aquawise.waterdemand.entity.SeasonalEstimateMonth;
import tn.aquawise.waterdemand.repository.SeasonalEstimateStore.Stored;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static tn.aquawise.waterdemand.service.WeeklyPlanMapper.decimal;

/** Builds the JSON answers of saved seasonal estimates from the database rows. No other service is needed. */
final class SeasonalEstimateMapper {
    static final List<String> LIMITS = List.of(
            "Built from past years. Not a prediction.",
            "Reference crop water use, not a pumping order.",
            "Rain is not subtracted.");

    private SeasonalEstimateMapper() {}

    static SavedSeasonResponse toResponse(Stored stored) {
        var row = stored.estimate();
        var inputs = new SavedSeasonInputs(row.getCropCode(), row.getCropProfileVersion(), row.getKcSource(),
                row.getSeasonFirstDay(), row.getSeasonLastDay(), decimal(row.getAreaM2()),
                decimal(row.getEfficiencyFraction()), row.getEfficiencyFraction() == null ? "UNKNOWN" : "DECLARED",
                decimal(row.getLatitude()), decimal(row.getLongitude()), row.getClimateProvider(),
                row.getClimateFromYear(), row.getClimateToYear(), row.getClimateComputedAt());
        return new SavedSeasonResponse(row.getId(), row.getLabel(), row.getPlantingId(), row.getPlotId(), row.getFarmId(),
                row.getFromMonth(), row.getMonthCount(), row.getMethodVersion(), "SCENARIO", row.isDemoData(),
                row.getCreatedAt(), inputs, scenarios(stored), LIMITS);
    }

    static SeasonSummaryResponse toSummary(Stored stored) {
        var row = stored.estimate();
        Map<SeasonScenario, SeasonTotals> totals = new EnumMap<>(SeasonScenario.class);
        scenarios(stored).forEach(result -> totals.put(result.scenario(), result.totals()));
        return new SeasonSummaryResponse(row.getId(), row.getLabel(), row.getPlantingId(), row.getPlotId(), row.getCropCode(),
                row.getFromMonth(), row.getMonthCount(), row.getClimateFromYear(), row.getClimateToYear(), row.isDemoData(),
                row.getCreatedAt(), totals);
    }

    private static List<SeasonScenarioResult> scenarios(Stored stored) {
        return Arrays.stream(SeasonScenario.values()).map(scenario -> {
            var months = stored.months().stream().filter(row -> row.getScenario() == scenario)
                    .map(SeasonalEstimateMapper::toMonth).toList();
            BigDecimal gross = sum(months, SeasonScenarioMonth::grossM3);
            var totals = new SeasonTotals(sum(months, SeasonScenarioMonth::etcMm), sum(months, SeasonScenarioMonth::cropUseM3),
                    gross, gross == null ? "UNKNOWN" : "SCENARIO");
            return new SeasonScenarioResult(scenario, months, totals);
        }).toList();
    }

    private static SeasonScenarioMonth toMonth(SeasonalEstimateMonth row) {
        return new SeasonScenarioMonth(row.getEstimateMonth(), row.getDaysInMonth(), row.getSeasonDays(),
                decimal(row.getPastMonthEt0Mm()), decimal(row.getEt0Mm()), decimal(row.getMeanKc()),
                decimal(row.getEtcMm()), decimal(row.getCropUseM3()), decimal(row.getGrossM3()));
    }

    /** One unknown value makes the whole sum unknown (null): it is never counted as zero. */
    static <T> BigDecimal sum(List<T> rows, Function<T, BigDecimal> field) {
        BigDecimal total = BigDecimal.ZERO;
        for (T row : rows) {
            BigDecimal value = field.apply(row);
            if (value == null) {
                return null;
            }
            total = total.add(value);
        }
        return decimal(total);
    }
}
