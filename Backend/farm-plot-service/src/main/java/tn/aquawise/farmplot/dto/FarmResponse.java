
package tn.aquawise.farmplot.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record FarmResponse(
        UUID id,
        String name,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal areaM2,
        Instant createdAt
) {
}
