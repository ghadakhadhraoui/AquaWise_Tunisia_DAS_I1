
package tn.aquawise.farmplot.dto;

import java.math.BigDecimal;

public record FarmRequest(
        String name,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal areaM2
) {
}
