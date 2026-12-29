package tn.aquawise.waterdemand.calculator;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;

/**
 * FAO-56 single crop coefficient formulas. No Spring, no database, no HTTP: only arithmetic.
 * ETc (mm) = ET0 (mm) × Kc; crop use (m³) = ETc (mm) × area (m²) / 1000; gross (m³) = crop use / efficiency.
 */
@Component
public class WaterDemandCalculator {
    private static final int LITERS_PER_CUBIC_METER = 1000;
    private static final MathContext PRECISION = MathContext.DECIMAL64;

    public double calculateETc(double et0, double kc) {
        validateNonNegative(et0, "ET0");
        validateNonNegative(kc, "Kc");

        return et0 * kc;
    }

    public double calculateCropUse(double etc, double areaM2) {
        validateNonNegative(etc, "ETc");

        if (!Double.isFinite(areaM2) || areaM2 <= 0) {
            throw new IllegalArgumentException(
                    "Plot area must be greater than zero."
            );
        }

        return (etc * areaM2) / LITERS_PER_CUBIC_METER;
    }

    public double calculateGrossVolume(double cropUseM3,
                                       double efficiency) {
        validateNonNegative(cropUseM3, "Crop water volume");

        if (!Double.isFinite(efficiency)
                || efficiency <= 0 || efficiency > 1) {
            throw new IllegalArgumentException(
                    "Efficiency must be greater than 0 and at most 1."
            );
        }

        return cropUseM3 / efficiency;
    }

    /** One day of a weekly plan, with exact decimals. The inputs are already validated by the service. */
    public DailyDemand calculateDay(BigDecimal et0, BigDecimal kc, BigDecimal areaM2, BigDecimal efficiency) {
        BigDecimal etc = et0.multiply(kc);
        BigDecimal cropUse = etc.multiply(areaM2).divide(BigDecimal.valueOf(LITERS_PER_CUBIC_METER));
        BigDecimal gross = efficiency == null ? null : cropUse.divide(efficiency, 30, RoundingMode.HALF_EVEN);
        return new DailyDemand(etc, cropUse, gross);
    }

    /**
     * One month of a seasonal scenario. The month's past ET0 total is counted only for the days with a crop:
     * et0 = monthTotal × seasonDays / daysInMonth. A null efficiency gives a null gross volume.
     */
    public MonthlyDemand calculateMonth(BigDecimal monthEt0TotalMm, int daysInMonth, List<BigDecimal> dailyKc,
                                        BigDecimal areaM2, BigDecimal efficiency) {
        BigDecimal seasonDays = BigDecimal.valueOf(dailyKc.size());
        BigDecimal et0 = monthEt0TotalMm.multiply(seasonDays).divide(BigDecimal.valueOf(daysInMonth), PRECISION);
        BigDecimal meanKc = dailyKc.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(seasonDays, PRECISION);
        BigDecimal etc = et0.multiply(meanKc, PRECISION);
        BigDecimal cropUse = etc.multiply(areaM2).divide(BigDecimal.valueOf(LITERS_PER_CUBIC_METER), PRECISION);
        BigDecimal gross = efficiency == null ? null : cropUse.divide(efficiency, PRECISION);
        return new MonthlyDemand(et0, meanKc, etc, cropUse, gross);
    }

    public record DailyDemand(BigDecimal etcMm, BigDecimal cropUseM3, BigDecimal grossM3) {}

    public record MonthlyDemand(BigDecimal et0Mm, BigDecimal meanKc, BigDecimal etcMm, BigDecimal cropUseM3,
                                BigDecimal grossM3) {}

    private void validateNonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(
                    name + " must be finite and non-negative."
            );
        }
    }
}
