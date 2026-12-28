package tn.aquawise.farm;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FarmOwnershipTest {
    @Test void onlyMatchingAuthenticatedSubjectOwnsFarm(){
        Farm farm=new Farm("Demo","Kairouan","subject-a");
        assertTrue(farm.ownedBy("subject-a"));
        assertFalse(farm.ownedBy("subject-b"));
        assertFalse(farm.ownedBy(null));
    }
}
