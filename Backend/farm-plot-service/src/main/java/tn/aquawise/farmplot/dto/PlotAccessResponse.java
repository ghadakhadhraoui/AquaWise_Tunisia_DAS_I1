package tn.aquawise.farmplot.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record PlotAccessResponse(

        UUID plotId,

        UUID farmId,

        String ownerSub,

        boolean allowed,

        BigDecimal areaM2,

        BigDecimal latitude,

        BigDecimal longitude,

        String locationSource,
        boolean archived

) {
}