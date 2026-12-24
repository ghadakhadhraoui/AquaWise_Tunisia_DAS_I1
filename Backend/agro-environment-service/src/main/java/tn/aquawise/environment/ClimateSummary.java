package tn.aquawise.environment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ClimateSummary(UUID plotId, int month, BigDecimal rainMm, String source,
                             Instant sourceTimestamp) {
}
