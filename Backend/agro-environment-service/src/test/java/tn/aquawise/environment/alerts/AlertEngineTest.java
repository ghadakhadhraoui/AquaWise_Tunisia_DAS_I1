package tn.aquawise.environment.alerts;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;
import static tn.aquawise.environment.alerts.AlertType.*;

/** All temperatures and rainfall amounts below are artificial test fixtures. */
class AlertEngineTest {
    private final AlertEngine engine = new AlertEngine();
    private final LocalDate today = LocalDate.of(2026, 11, 30);

    private AlertEngine.ForecastDay day(String temperature, String rainfall) {
        return new AlertEngine.ForecastDay(temperature == null ? null : new BigDecimal(temperature),
                rainfall == null ? null : new BigDecimal(rainfall));
    }

    @Test void temperatureThresholdIsInclusiveAndOnlyMatchesAvailableFutureDays() {
        var forecast = Map.of(today.minusDays(1), day("45", "0"), today, day("39.9", "0"),
                today.plusDays(1), day("40", "0"), today.plusDays(2), day("41", "0"),
                today.plusDays(3), day(null, "0"), today.plusDays(7), day("50", "0"));
        var results = engine.evaluate(HIGH_TEMPERATURE, new BigDecimal("40"), today, forecast);
        assertThat(results).hasSize(2);
        assertThat(results).extracting(AlertEngine.Match::forecastStart)
                .containsExactly(today.plusDays(1), today.plusDays(2));
        assertThat(results).allSatisfy(match -> assertThat(match.unit()).isEqualTo("C"));
    }

    @Test void rainfallThresholdIsInclusiveAndMissingOrNegativeRainIsNotUsed() {
        var forecast = Map.of(today, day("30", "49.9"), today.plusDays(1), day("30", "50"),
                today.plusDays(2), day("30", null), today.plusDays(3), day("30", "-1"));
        var results = engine.evaluate(HEAVY_RAINFALL, new BigDecimal("50"), today, forecast);
        assertThat(results).hasSize(1);
        assertThat(results.get(0).forecastValue()).isEqualByComparingTo("50");
        assertThat(results.get(0).unit()).isEqualTo("mm");
    }

    @Test void dryPeriodRequiresEveryConsecutiveDayBelowTheCutoff() {
        var forecast = Map.of(today, day("30", "0"), today.plusDays(1), day("30", "0.9"),
                today.plusDays(2), day("30", "0.5"));
        var results = engine.evaluate(PROLONGED_DRY_WEATHER, new BigDecimal("3"), today, forecast);
        assertThat(results).containsExactly(new AlertEngine.Match(PROLONGED_DRY_WEATHER,
                today, today.plusDays(2), new BigDecimal("3"), new BigDecimal("3"), "days"));
    }

    @Test void incompleteOrInvalidRainNeverCreatesDryWeatherNotice() {
        for (String rain : new String[] {null, "-0.1", "1", "20"}) {
            var forecast = Map.of(today, day("30", "0"), today.plusDays(1), day("30", rain));
            assertThat(engine.evaluate(PROLONGED_DRY_WEATHER, new BigDecimal("2"), today, forecast)).isEmpty();
        }
        assertThat(engine.evaluate(PROLONGED_DRY_WEATHER, new BigDecimal("2"), today,
                Map.of(today, day("30", "0"), today.plusDays(2), day("30", "0")))).isEmpty();
    }

    @Test void validatesAllThresholdRangesIncludingFractionalDryDays() {
        for (String threshold : new String[] {"-20", "60"})
            assertThatCode(() -> AlertEngine.validateThreshold(HIGH_TEMPERATURE, new BigDecimal(threshold))).doesNotThrowAnyException();
        for (String threshold : new String[] {"-20.01", "60.01"})
            assertThatIllegalArgumentException().isThrownBy(() -> AlertEngine.validateThreshold(HIGH_TEMPERATURE, new BigDecimal(threshold)));
        for (String threshold : new String[] {"0.1", "500"})
            assertThatCode(() -> AlertEngine.validateThreshold(HEAVY_RAINFALL, new BigDecimal(threshold))).doesNotThrowAnyException();
        for (String threshold : new String[] {"0", "-1", "500.01"})
            assertThatIllegalArgumentException().isThrownBy(() -> AlertEngine.validateThreshold(HEAVY_RAINFALL, new BigDecimal(threshold)));
        for (String threshold : new String[] {"2", "7", "3.00"})
            assertThatCode(() -> AlertEngine.validateThreshold(PROLONGED_DRY_WEATHER, new BigDecimal(threshold))).doesNotThrowAnyException();
        for (String threshold : new String[] {"1", "8", "2.5"})
            assertThatIllegalArgumentException().isThrownBy(() -> AlertEngine.validateThreshold(PROLONGED_DRY_WEATHER, new BigDecimal(threshold)));
        assertThatIllegalArgumentException().isThrownBy(() -> AlertEngine.validateThreshold(null, BigDecimal.ONE));
        assertThatIllegalArgumentException().isThrownBy(() -> AlertEngine.validateThreshold(HIGH_TEMPERATURE, null));
    }

    @Test void cutoffIsConfigurableAndMustBeValid() {
        var forecast = Map.of(today, day("30", "0.5"), today.plusDays(1), day("30", "0"));
        assertThat(new AlertEngine(new BigDecimal("0.5")).evaluate(PROLONGED_DRY_WEATHER,
                new BigDecimal("2"), today, forecast)).isEmpty();
        for (String cutoff : new String[] {"0", "-1", "10.01"})
            assertThatIllegalArgumentException().isThrownBy(() -> new AlertEngine(new BigDecimal(cutoff)));
        assertThatIllegalArgumentException().isThrownBy(() -> new AlertEngine(null));
    }

    @Test void evaluationDoesNotMutateInputAndDoesNotInventMissingValues() {
        var forecast = new HashMap<LocalDate, AlertEngine.ForecastDay>();
        forecast.put(today, day(null, null));
        var before = new HashMap<>(forecast);
        assertThat(engine.evaluate(HIGH_TEMPERATURE, new BigDecimal("40"), today, forecast)).isEmpty();
        assertThat(engine.evaluate(HEAVY_RAINFALL, new BigDecimal("50"), today, Map.of())).isEmpty();
        assertThat(forecast).isEqualTo(before);
    }
}
