package tn.aquawise.environment.alerts;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Pure forecast calculations; no database, HTTP calls or notification delivery. */
public final class AlertEngine {
    public enum Operator {
        GT, GTE, LT, LTE, EQ;
        public String symbol() {
            return switch (this) { case GT -> ">"; case GTE -> "≥"; case LT -> "<"; case LTE -> "≤"; case EQ -> "="; };
        }
    }

    /** Compare available observations only. Callers must handle missing values as unknown. */
    public static boolean compare(BigDecimal value, BigDecimal threshold, Operator operator) {
        Objects.requireNonNull(value, "Missing observations cannot be compared");
        Objects.requireNonNull(threshold, "Threshold is required");
        int comparison = value.compareTo(threshold);
        return switch (Objects.requireNonNull(operator, "Operator is required")) {
            case GT -> comparison > 0;
            case GTE -> comparison >= 0;
            case LT -> comparison < 0;
            case LTE -> comparison <= 0;
            case EQ -> comparison == 0;
        };
    }

    private static final BigDecimal MIN_TEMPERATURE = new BigDecimal("-20");
    private static final BigDecimal MAX_TEMPERATURE = new BigDecimal("60");
    private static final BigDecimal MAX_RAIN = new BigDecimal("500");
    private final BigDecimal dryDayRainLimit;

    public AlertEngine() {
        this(BigDecimal.ONE);
    }

    public AlertEngine(BigDecimal dryDayRainLimit) {
        if (dryDayRainLimit == null || dryDayRainLimit.signum() <= 0
                || dryDayRainLimit.compareTo(BigDecimal.TEN) > 0) {
            throw new IllegalArgumentException("Dry-day rainfall cutoff must be greater than 0 and at most 10 mm");
        }
        this.dryDayRainLimit = dryDayRainLimit;
    }

    public static void validateThreshold(AlertType type, BigDecimal threshold) {
        if (type == null || threshold == null) {
            throw new IllegalArgumentException("Alert type and threshold are required");
        }
        boolean valid = switch (type) {
            case HIGH_TEMPERATURE -> threshold.compareTo(MIN_TEMPERATURE) >= 0
                    && threshold.compareTo(MAX_TEMPERATURE) <= 0;
            case HEAVY_RAINFALL -> threshold.signum() > 0 && threshold.compareTo(MAX_RAIN) <= 0;
            case PROLONGED_DRY_WEATHER -> threshold.stripTrailingZeros().scale() <= 0
                    && threshold.compareTo(BigDecimal.valueOf(2)) >= 0
                    && threshold.compareTo(BigDecimal.valueOf(7)) <= 0;
        };
        if (!valid) {
            throw new IllegalArgumentException("Threshold is outside the documented range for " + type);
        }
    }

    /** Evaluates the seven-day horizon beginning at the supplied Tunisia calendar date.
     * Dry-weather notices cover the next N consecutive days, as in the archived prototype.
     * Missing source values are unknown; an empty result does not establish safe conditions.
     */
    public List<Match> evaluate(AlertType type, BigDecimal threshold,
                                LocalDate firstDay, Map<LocalDate, ForecastDay> forecast) {
        validateThreshold(type, threshold);
        Objects.requireNonNull(firstDay, "First forecast date is required");
        Objects.requireNonNull(forecast, "Forecast is required");
        if (type == AlertType.PROLONGED_DRY_WEATHER) {
            int days = threshold.intValueExact();
            for (int i = 0; i < days; i++) {
                ForecastDay day = forecast.get(firstDay.plusDays(i));
                if (day == null || day.rainMm() == null || day.rainMm().signum() < 0
                        || day.rainMm().compareTo(dryDayRainLimit) >= 0) {
                    return List.of();
                }
            }
            return List.of(new Match(type, firstDay, firstDay.plusDays(days - 1),
                    threshold, BigDecimal.valueOf(days), "days"));
        }
        List<Match> matches = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate date = firstDay.plusDays(i);
            ForecastDay day = forecast.get(date);
            if (day == null) {
                continue;
            }
            BigDecimal value = type == AlertType.HIGH_TEMPERATURE ? day.maximumTemperatureC() : day.rainMm();
            if (value == null || (type == AlertType.HEAVY_RAINFALL && value.signum() < 0)) {
                continue;
            }
            if (value.compareTo(threshold) >= 0) {
                matches.add(new Match(type, date, date, threshold, value,
                        type == AlertType.HIGH_TEMPERATURE ? "C" : "mm"));
            }
        }
        return List.copyOf(matches);
    }

    public record ForecastDay(BigDecimal maximumTemperatureC, BigDecimal rainMm) { }

    /** An evaluation result, not a persisted or delivered notification. */
    public record Match(AlertType type, LocalDate forecastStart, LocalDate forecastEnd,
                        BigDecimal threshold, BigDecimal forecastValue, String unit) { }
}
