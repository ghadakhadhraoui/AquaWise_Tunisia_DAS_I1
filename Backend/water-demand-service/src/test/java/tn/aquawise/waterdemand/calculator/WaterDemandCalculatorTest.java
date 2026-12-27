package tn.aquawise.waterdemand.calculator;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WaterDemandCalculatorTest {

    private final WaterDemandCalculator calculator =
            new WaterDemandCalculator();

    @Test
    void shouldCalculateETc() {
        double result = calculator.calculateETc(6.0, 1.15);

        assertEquals(6.9, result, 0.0001);
    }

    @Test
    void shouldCalculateCropUse() {
        double result = calculator.calculateCropUse(6.9, 5000);

        assertEquals(34.5, result, 0.0001);
    }

    @Test
    void shouldCalculateGrossVolume() {
        double result = calculator.calculateGrossVolume(34.5, 0.9);

        assertEquals(38.333333, result, 0.0001);
    }
    @Test
    void shouldRejectZeroEfficiency() {
        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculateGrossVolume(34.5, 0.0)
        );
    }
    @Test
    void shouldAcceptFullEfficiency() {
        double result =
                calculator.calculateGrossVolume(34.5, 1.0);

        assertEquals(34.5, result, 0.0001);
    }

    @Test
    void shouldRejectEfficiencyAboveOne() {
        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculateGrossVolume(34.5, 1.5)
        );
    }
    @Test
    void shouldRejectNegativeET0() {
        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculateETc(-5.0, 1.15)
        );
    }

    @Test
    void shouldRejectNegativeKc() {
        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculateETc(6.0, -1.15)
        );
    }

    @Test
    void shouldRejectZeroArea() {
        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculateCropUse(6.9, 0)
        );
    }
}