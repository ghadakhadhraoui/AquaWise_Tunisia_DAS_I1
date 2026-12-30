package tn.aquawise.waterdemand.service;

import org.springframework.http.HttpStatus;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse.SeasonScenarioMonth;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse.SeasonScenarioResult;
import tn.aquawise.waterdemand.dto.response.SeasonComparisonResponse;
import tn.aquawise.waterdemand.dto.response.SeasonComparisonResponse.SeasonDifference;
import tn.aquawise.waterdemand.dto.response.SeasonComparisonResponse.SeasonInputChange;
import tn.aquawise.waterdemand.dto.response.SeasonComparisonResponse.SeasonMonthComparison;
import tn.aquawise.waterdemand.dto.response.SeasonComparisonResponse.SeasonScenarioComparison;
import tn.aquawise.waterdemand.exception.ApiException;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static tn.aquawise.waterdemand.service.WeeklyPlanMapper.decimal;

/**
 * Compares two saved estimates. No Spring, no database, no HTTP: only rules and arithmetic.
 * Compatible means: same plot, same calculation method, both real or both demonstration, and a common calendar month.
 * An estimate has at most 12 months, so a calendar month (July) appears at most once in each of them.
 */
final class SeasonalComparison {
    private static final String SHARED_MONTHS =
            "Months are matched by calendar month. The totals count only the months that both estimates have.";
    private static final String NO_CAUSE =
            "The changed inputs are listed as facts. This comparison does not measure how much each one contributed.";
    private static final String GROSS_UNKNOWN =
            "The irrigation efficiency is unknown in at least one estimate, so the gross difference is unknown.";

    private SeasonalComparison() {}

    static SeasonComparisonResponse compare(SavedSeasonResponse first, SavedSeasonResponse second) {
        List<String> obstacles = new ArrayList<>();
        if (!first.plotId().equals(second.plotId())) {
            obstacles.add("different plots");
        }
        if (!first.methodVersion().equals(second.methodVersion())) {
            obstacles.add("different calculation methods");
        }
        if (first.demoData() != second.demoData()) {
            obstacles.add("real data against demonstration data");
        }
        if (!obstacles.isEmpty()) {
            throw notComparable(String.join(", ", obstacles));
        }

        List<SeasonScenarioComparison> scenarios = new ArrayList<>();
        for (int i = 0; i < first.scenarios().size(); i++) {
            scenarios.add(scenario(first.scenarios().get(i), second.scenarios().get(i)));
        }
        if (scenarios.get(0).months().isEmpty()) {
            throw notComparable("no calendar month in common");
        }

        List<String> notes = new ArrayList<>(List.of(SHARED_MONTHS, NO_CAUSE));
        if (first.inputs().efficiencyFraction() == null || second.inputs().efficiencyFraction() == null) {
            notes.add(GROSS_UNKNOWN);
        }
        // The three scenarios of an estimate always have the same months.
        var firstMonths = first.scenarios().get(0).months();
        var secondMonths = second.scenarios().get(0).months();
        return new SeasonComparisonResponse(first.id(), second.id(), changedInputs(first, second), scenarios,
                without(firstMonths, secondMonths), without(secondMonths, firstMonths), notes);
    }

    private static SeasonScenarioComparison scenario(SeasonScenarioResult first, SeasonScenarioResult second) {
        List<SeasonScenarioMonth> firstShared = new ArrayList<>(), secondShared = new ArrayList<>();
        List<SeasonMonthComparison> months = new ArrayList<>();
        for (var a : first.months()) {
            var b = sameCalendarMonth(second.months(), a);
            if (b != null) {
                firstShared.add(a);
                secondShared.add(b);
                months.add(new SeasonMonthComparison(a.month(), b.month(), changedInputs(a, b),
                        difference(a.etcMm(), b.etcMm()), difference(a.cropUseM3(), b.cropUseM3()),
                        difference(a.grossM3(), b.grossM3())));
            }
        }
        return new SeasonScenarioComparison(first.scenario(), months,
                total(firstShared, secondShared, SeasonScenarioMonth::etcMm),
                total(firstShared, secondShared, SeasonScenarioMonth::cropUseM3),
                total(firstShared, secondShared, SeasonScenarioMonth::grossM3));
    }

    private static List<SeasonInputChange> changedInputs(SavedSeasonResponse first, SavedSeasonResponse second) {
        var a = first.inputs();
        var b = second.inputs();
        List<SeasonInputChange> changes = new ArrayList<>();
        add(changes, "plantingId", first.plantingId(), second.plantingId());
        add(changes, "fromMonth", first.fromMonth(), second.fromMonth());
        add(changes, "months", first.months(), second.months());
        add(changes, "cropCode", a.cropCode(), b.cropCode());
        add(changes, "cropProfileVersion", a.cropProfileVersion(), b.cropProfileVersion());
        add(changes, "kcSource", a.kcSource(), b.kcSource());
        add(changes, "seasonFirstDay", a.seasonFirstDay(), b.seasonFirstDay());
        add(changes, "seasonLastDay", a.seasonLastDay(), b.seasonLastDay());
        add(changes, "areaM2", a.areaM2(), b.areaM2());
        add(changes, "efficiencyFraction", a.efficiencyFraction(), b.efficiencyFraction());
        add(changes, "latitude", a.latitude(), b.latitude());
        add(changes, "longitude", a.longitude(), b.longitude());
        add(changes, "climateProvider", a.climateProvider(), b.climateProvider());
        add(changes, "climateFromYear", a.climateFromYear(), b.climateFromYear());
        add(changes, "climateToYear", a.climateToYear(), b.climateToYear());
        return changes;
    }

    private static List<SeasonInputChange> changedInputs(SeasonScenarioMonth first, SeasonScenarioMonth second) {
        List<SeasonInputChange> changes = new ArrayList<>();
        add(changes, "daysInMonth", first.daysInMonth(), second.daysInMonth());
        add(changes, "seasonDays", first.seasonDays(), second.seasonDays());
        add(changes, "pastMonthEt0Mm", first.pastMonthEt0Mm(), second.pastMonthEt0Mm());
        add(changes, "meanKc", first.meanKc(), second.meanKc());
        return changes;
    }

    private static void add(List<SeasonInputChange> changes, String field, Object first, Object second) {
        String before = text(first), after = text(second);
        if (before == null ? after != null : !before.equals(after)) {
            changes.add(new SeasonInputChange(field, before, after));
        }
    }

    /** 0.90 and 0.9 are the same number, so they must give the same text. */
    private static String text(Object value) {
        return value instanceof BigDecimal number ? decimal(number).toPlainString() : value == null ? null : value.toString();
    }

    private static SeasonDifference total(List<SeasonScenarioMonth> first, List<SeasonScenarioMonth> second,
                                          Function<SeasonScenarioMonth, BigDecimal> field) {
        return difference(SeasonalEstimateMapper.sum(first, field), SeasonalEstimateMapper.sum(second, field));
    }

    static SeasonDifference difference(BigDecimal first, BigDecimal second) {
        if (first == null || second == null) {
            return new SeasonDifference(first, second, null, null);
        }
        BigDecimal change = decimal(second.subtract(first));
        BigDecimal percent = first.signum() == 0 ? null
                : decimal(change.multiply(BigDecimal.valueOf(100)).divide(first, MathContext.DECIMAL64));
        return new SeasonDifference(first, second, change, percent);
    }

    private static List<String> without(List<SeasonScenarioMonth> months, List<SeasonScenarioMonth> others) {
        return months.stream().filter(month -> sameCalendarMonth(others, month) == null)
                .map(SeasonScenarioMonth::month).toList();
    }

    private static SeasonScenarioMonth sameCalendarMonth(List<SeasonScenarioMonth> months, SeasonScenarioMonth wanted) {
        return months.stream().filter(month -> YearMonth.parse(month.month()).getMonth()
                == YearMonth.parse(wanted.month()).getMonth()).findFirst().orElse(null);
    }

    private static ApiException notComparable(String reason) {
        return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "ESTIMATES_NOT_COMPARABLE",
                "These estimates cannot be compared: " + reason + ".");
    }
}
