package tn.aquawise.environment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SoilObservation(UUID plotId, String texture, BigDecimal pH, String source,
                              Instant sourceTimestamp) {
}
