
package tn.aquawise.farmplot.dto;

import tn.aquawise.farmplot.entity.Plot.IrrigationMethod;

import java.math.BigDecimal;

public record PlotRequest(
        String name,
        BigDecimal areaM2,
        BigDecimal latitude,
        BigDecimal longitude,
        IrrigationMethod irrigationMethod,
        BigDecimal efficiencyFraction,
        BigDecimal flowLps
) {
}
