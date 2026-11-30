package tn.aquawise.budget;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class BudgetRulesTest {
    @Test void unknownSupplyOrDemandDoesNotBecomeZero(){assertEquals("UNKNOWN",BudgetRules.compare(null,BigDecimal.TEN).status());assertNull(BudgetRules.compare(BigDecimal.ONE,null).gapM3());}
    @Test void positiveSupplyMinusDemandGapIsSufficient(){BudgetResult r=BudgetRules.compare(new BigDecimal("80"),new BigDecimal("100"));assertEquals(0,r.gapM3().compareTo(new BigDecimal("20")));assertEquals("SUFFICIENT",r.status());}
    @Test void negativeGapIsInsufficient(){assertEquals("INSUFFICIENT",BudgetRules.compare(new BigDecimal("101"),new BigDecimal("100")).status());}
}
