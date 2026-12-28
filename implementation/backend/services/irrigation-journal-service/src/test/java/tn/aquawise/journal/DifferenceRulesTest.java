package tn.aquawise.journal;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class DifferenceRulesTest {
    @Test void flagsOnlyDifferencesGreaterThanConfiguredThreshold(){
        assertFalse(DifferenceRules.compare(new BigDecimal("100"),new BigDecimal("110"),new BigDecimal("0.10")).flagged());
        assertTrue(DifferenceRules.compare(new BigDecimal("100"),new BigDecimal("111"),new BigDecimal("0.10")).flagged());
    }
    @Test void flagsAnyActualVolumeWhenPlanIsZero(){assertTrue(DifferenceRules.compare(BigDecimal.ZERO,BigDecimal.ONE,new BigDecimal("0.10")).flagged());}
}
