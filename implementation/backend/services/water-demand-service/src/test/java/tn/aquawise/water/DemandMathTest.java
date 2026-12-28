package tn.aquawise.water;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class DemandMathTest {
    @Test void convertsUnitsAndEfficiencyWithoutExtraAgriculturalConstants(){
        WaterVolumes result=DemandMath.calculate(new BigDecimal("1.25"),new BigDecimal("0.8"),new BigDecimal("1000"),new BigDecimal("0.5"));
        assertEquals(new BigDecimal("1.000"),result.etcMm());
        assertEquals(new BigDecimal("1.00000000"),result.netM3());
        assertEquals(new BigDecimal("2.00000000"),result.grossM3());
    }
    @Test void rejectsUnknownAndInvalidEfficiency(){
        assertThrows(IllegalArgumentException.class,()->DemandMath.calculate(BigDecimal.ONE,BigDecimal.ONE,BigDecimal.TEN,null));
        assertThrows(IllegalArgumentException.class,()->DemandMath.calculate(BigDecimal.ONE,BigDecimal.ONE,BigDecimal.TEN,new BigDecimal("1.1")));
    }
}
