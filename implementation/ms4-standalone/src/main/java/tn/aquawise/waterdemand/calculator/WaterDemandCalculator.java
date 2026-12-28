package tn.aquawise.waterdemand.calculator;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class WaterDemandCalculator {
    private static final int LITERS_PER_CUBIC_METER = 1000;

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

    /** Calculates from inputs already validated by the weekly workflow. */
    public DailyDemand calculateDay(BigDecimal et0, BigDecimal kc, BigDecimal areaM2, BigDecimal efficiency) {
        BigDecimal etc = et0.multiply(kc);
        BigDecimal cropUse = etc.multiply(areaM2).divide(BigDecimal.valueOf(LITERS_PER_CUBIC_METER));
        BigDecimal gross = efficiency == null ? null : cropUse.divide(efficiency, 30, RoundingMode.HALF_EVEN);
        return new DailyDemand(etc, cropUse, gross);
    }

    public record DailyDemand(BigDecimal etcMm, BigDecimal cropUseM3, BigDecimal grossM3) {}

    private void validateNonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(
                    name + " must be finite and non-negative."
            );
        }
    }
}
