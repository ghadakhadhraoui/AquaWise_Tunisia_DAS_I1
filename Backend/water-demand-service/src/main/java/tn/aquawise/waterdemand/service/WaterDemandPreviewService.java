package tn.aquawise.waterdemand.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.waterdemand.calculator.WaterDemandCalculator;
import tn.aquawise.waterdemand.dto.response.WaterDemandPreviewResponse;

/** One day of water from values given by the caller. Nothing is saved and no other service is called. */
@Service
public class WaterDemandPreviewService {
    private final WaterDemandCalculator calculator;

    public WaterDemandPreviewService(WaterDemandCalculator calculator) {
        this.calculator = calculator;
    }

    public WaterDemandPreviewResponse preview(double et0, double kc, double areaM2, double efficiency) {
        try {
            double etc = calculator.calculateETc(et0, kc);
            double cropUse = calculator.calculateCropUse(etc, areaM2);
            double gross = calculator.calculateGrossVolume(cropUse, efficiency);
            if (!Double.isFinite(gross)) {
                throw new IllegalArgumentException("Calculated volume is too large.");
            }
            return new WaterDemandPreviewResponse(etc, cropUse, gross);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }
}
