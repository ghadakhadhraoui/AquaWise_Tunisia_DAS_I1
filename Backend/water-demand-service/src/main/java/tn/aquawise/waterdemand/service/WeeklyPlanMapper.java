package tn.aquawise.waterdemand.service;

import tn.aquawise.waterdemand.dto.response.WeeklyPlanResponse;
import tn.aquawise.waterdemand.entity.DailyEstimate;
import tn.aquawise.waterdemand.entity.WeekEstimate;
import tn.aquawise.waterdemand.repository.WeeklyPlanStore;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

/** Builds the JSON answer of a weekly plan from the saved rows, with the totals of the days. */
final class WeeklyPlanMapper {
    static final List<String> LIMITS = List.of(
            "Reference crop water use, not a pumping order.",
            "Forecast rain is shown, not subtracted.",
            "No soil water balance: it does not say when to irrigate.");

    private WeeklyPlanMapper() {}

    static WeeklyPlanResponse toResponse(WeeklyPlanStore.Revision revision) {
        WeekEstimate week = revision.estimate();
        List<WeeklyPlanResponse.Day> days = revision.days().stream().map(WeeklyPlanMapper::toDay).toList();
        boolean grossKnown = week.getEfficiencyFraction() != null;
        var inputs = new WeeklyPlanResponse.Inputs(decimal(week.getAreaM2()), decimal(week.getEfficiencyFraction()),
                grossKnown ? "DECLARED" : "UNKNOWN", week.getCropCode(), week.getCropProfileVersion(),
                week.getWeatherProvider(), week.getWeatherFetchedAt(), week.isWeatherStale(), "FORECAST");
        var totals = new WeeklyPlanResponse.Totals(sum(days, WeeklyPlanResponse.Day::etcMm),
                sum(days, WeeklyPlanResponse.Day::cropUseM3),
                grossKnown ? sum(days, WeeklyPlanResponse.Day::grossM3) : null,
                sum(days, WeeklyPlanResponse.Day::rainMm),
                grossKnown ? "ESTIMATED" : "UNKNOWN");
        return new WeeklyPlanResponse(revision.plan().getId(), week.getRevision(), revision.plan().getPlantingId(),
                week.getPlotId(), week.getFarmId(), week.getMethodVersion(), inputs, days, totals, "ESTIMATED",
                LIMITS, week.isDemoData());
    }

    private static WeeklyPlanResponse.Day toDay(DailyEstimate day) {
        return new WeeklyPlanResponse.Day(day.getEstimateDate(), decimal(day.getEt0Mm()), decimal(day.getKc()),
                decimal(day.getRainMm()), decimal(day.getEtcMm()), decimal(day.getCropUseM3()),
                decimal(day.getGrossM3()), day.getGrossM3() == null ? "UNKNOWN" : "ESTIMATED");
    }

    private static BigDecimal sum(List<WeeklyPlanResponse.Day> days, Function<WeeklyPlanResponse.Day, BigDecimal> field) {
        return decimal(days.stream().map(field).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    /** 34.500000 becomes 34.5, and 3E+1 becomes 30. */
    private static BigDecimal decimal(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal normalized = value.stripTrailingZeros();
        return normalized.scale() < 0 ? normalized.setScale(0) : normalized;
    }
}
