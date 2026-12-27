
package tn.aquawise.farmplot.dto;

import tn.aquawise.farmplot.entity.Plot.IrrigationMethod;

import java.math.BigDecimal;

public record IrrigationSetupRequest(
        IrrigationMethod irrigationMethod,
        BigDecimal efficiencyFraction,
        BigDecimal flowLps
) {
}
