package tn.aquawise.waterdemand.calculator;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;

/**
 * The checked data of one seasonal calculation, read once from MS3 (crop), MS1 (plot) and MS2 (past climate).
 * efficiencyFraction is null when the farmer did not declare it. dailyKc has every day of the period, by month.
 */
public record SeasonInputs(UUID plantingId, UUID plotId, UUID farmId, String cropCode, Integer cropProfileVersion,
                           String kcSource, LocalDate seasonFirstDay, LocalDate seasonLastDay,
                           BigDecimal areaM2, BigDecimal efficiencyFraction, BigDecimal latitude, BigDecimal longitude,
                           String climateProvider, int climateFromYear, int climateToYear, Instant climateComputedAt,
                           boolean demoData, Map<YearMonth, List<BigDecimal>> dailyKc,
                           Map<Integer, PastEt0> pastEt0) {

    /** ET0 totals (mm) of one calendar month in past years. A value that MS2 does not know stays null. */
    public record PastEt0(BigDecimal lowMm, BigDecimal typicalMm, BigDecimal highMm) {
        public BigDecimal of(SeasonScenario scenario) {
            return switch (scenario) {
                case LOW -> lowMm;
                case TYPICAL -> typicalMm;
                case HIGH -> highMm;
            };
        }
    }
}
