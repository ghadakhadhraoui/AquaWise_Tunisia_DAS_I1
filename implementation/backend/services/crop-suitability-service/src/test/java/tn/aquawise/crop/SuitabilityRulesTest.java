package tn.aquawise.crop;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SuitabilityRulesTest {
    @Test void doesNotClaimSuitabilityWithoutVerifiedRules(){
        SuitabilityResult result=SuitabilityRules.assess(false,true);
        assertEquals("UNKNOWN",result.status());
        assertTrue(result.reason().contains("no scientific suitability claim"));
    }
    @Test void incompleteEvidenceRemainsUnknownEvenWhenRulesExist(){assertEquals("UNKNOWN",SuitabilityRules.assess(true,false).status());}
}
