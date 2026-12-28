package tn.aquawise.environment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** texture is LIGHT, MEDIUM or HEAVY: the coarse, medium and fine classes of FAO. A missing value stays null. */
public record SoilObservation(UUID plotId, String texture, BigDecimal pH, String source, Instant sourceTimestamp,
                              BigDecimal clayPercent, BigDecimal sandPercent, String dataKind) {
    public SoilObservation(UUID plotId, String texture, BigDecimal pH, String source, Instant sourceTimestamp) {
        this(plotId, texture, pH, source, sourceTimestamp, null, null, pH == null ? "UNKNOWN" : "SIMULATED");
    }
}
