package tn.aquawise.waterdemand.calculator;

public class WaterDemandCalculator {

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

        return (etc * areaM2) / 1000;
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

    private void validateNonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(
                    name + " must be finite and non-negative."
            );
        }
    }
}