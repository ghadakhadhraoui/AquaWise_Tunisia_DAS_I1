package tn.aquawise.environment;

import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class EnvironmentFreshnessTest {
    @Test void marksOldOrMissingObservationsStale(){
        Instant now=Instant.parse("2026-06-01T12:00:00Z");
        assertTrue(EnvironmentFreshness.stale(null,now,Duration.ofHours(48)));
        assertTrue(EnvironmentFreshness.stale(now.minus(Duration.ofHours(49)),now,Duration.ofHours(48)));
        assertFalse(EnvironmentFreshness.stale(now.minus(Duration.ofHours(4)),now,Duration.ofHours(48)));
    }
}
