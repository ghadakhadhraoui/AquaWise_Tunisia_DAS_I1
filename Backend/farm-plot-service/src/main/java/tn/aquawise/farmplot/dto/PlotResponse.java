
package tn.aquawise.farmplot.dto;

import tn.aquawise.farmplot.entity.Plot.IrrigationMethod;
import tn.aquawise.farmplot.entity.Plot.EfficiencyKind;

import java.math.BigDecimal;
import java.util.UUID;

public record PlotResponse(
        UUID id,
        UUID farmId,
        String name,
        BigDecimal areaM2,
        BigDecimal latitude,
        BigDecimal longitude,
        String locationSource,
        IrrigationMethod irrigationMethod,
        BigDecimal efficiencyFraction,
        EfficiencyKind efficiencyKind,
        BigDecimal flowLps,
        boolean archived,
        boolean demoData
) {
}
