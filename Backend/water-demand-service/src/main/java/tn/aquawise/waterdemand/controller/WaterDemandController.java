package tn.aquawise.waterdemand.controller;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tn.aquawise.waterdemand.calculator.WaterDemandCalculator;

@RestController
@RequestMapping("/api/v1/water-estimates")
public class WaterDemandController {

    private final WaterDemandCalculator calculator =
            new WaterDemandCalculator();

    @GetMapping("/preview")
    public WaterDemandResponse preview(
            @RequestParam("et0") double et0,
            @RequestParam("kc") double kc,
            @RequestParam("areaM2") double areaM2,
            @RequestParam("efficiency") double efficiency) {

        try {
            double etc = calculator.calculateETc(et0, kc);

            double cropUse = calculator.calculateCropUse(
                    etc, areaM2);

            double gross = calculator.calculateGrossVolume(
                    cropUse, efficiency);

            if (!Double.isFinite(gross)) {
                throw new IllegalArgumentException(
                        "Calculated volume is too large.");
            }

            return new WaterDemandResponse(
                    etc, cropUse, gross);

        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    public record WaterDemandResponse(
            double etcMm,
            double cropUseM3,
            double grossM3
    ) {}
}