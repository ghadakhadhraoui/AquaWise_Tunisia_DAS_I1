package tn.aquawise.waterdemand.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tn.aquawise.waterdemand.calculator.WaterDemandCalculator;

@RestController
@RequestMapping("/api/v1/water-estimates")
public class WaterDemandController {

    private final WaterDemandCalculator calculator =
            new WaterDemandCalculator();

    @Operation(
            summary = "Preview one day of crop water demand",
            description = """
                    Computes ETc = ET0 × Kc, crop use = ETc × plot area / 1000, and gross volume = crop use / efficiency.
                    The caller supplies all inputs for one day under standard, non-water-stressed crop conditions.
                    The preview has no rainfall adjustment or soil water balance, fetches no external data,
                    and saves no estimate. Use the result as a reference estimate rather than an irrigation schedule.
                    """,
            responses = {
                    @ApiResponse(responseCode = "200", description = "Daily water demand estimate",
                            content = @Content(mediaType = "application/json",
                                    schema = @Schema(implementation = WaterDemandResponse.class))),
                    @ApiResponse(responseCode = "400",
                            description = "A required input is missing, malformed, non-finite or out of range, or the calculation exceeds the supported numeric range.",
                            content = @Content(mediaType = "application/json",
                                    examples = @ExampleObject(name = "Invalid input", value = """
                                            {"timestamp":"2026-12-02T00:00:00Z","status":400,"error":"Bad Request",
                                             "path":"/api/v1/water-estimates/preview"}
                                            """)))
            })
    @GetMapping("/preview")
    public WaterDemandResponse preview(
            @Parameter(description = "Daily reference evapotranspiration in mm/day. Must be finite and non-negative.",
                    example = "6.0", schema = @Schema(type = "number", format = "double", minimum = "0"))
            @RequestParam("et0") double et0,
            @Parameter(description = "Dimensionless crop coefficient for the crop and growth stage. Must be finite and non-negative.",
                    example = "1.15", schema = @Schema(type = "number", format = "double", minimum = "0"))
            @RequestParam("kc") double kc,
            @Parameter(description = "Plot area in square meters (m²). Must be finite and greater than zero.",
                    example = "5000", schema = @Schema(type = "number", format = "double",
                            minimum = "0", exclusiveMinimum = true))
            @RequestParam("areaM2") double areaM2,
            @Parameter(description = "Irrigation efficiency as a fraction greater than zero and at most one. Enter 0.9 for 90%.",
                    example = "0.9", schema = @Schema(type = "number", format = "double",
                            minimum = "0", exclusiveMinimum = true, maximum = "1"))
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
            @Schema(description = "Crop evapotranspiration as water depth for the estimated day (mm).",
                    example = "6.9", requiredMode = Schema.RequiredMode.REQUIRED)
            double etcMm,
            @Schema(description = "Crop water use over the plot for the estimated day (m³).",
                    example = "34.5", requiredMode = Schema.RequiredMode.REQUIRED)
            double cropUseM3,
            @Schema(description = "Gross water volume for the estimated day after accounting for irrigation efficiency (m³).",
                    example = "38.333333333333336", requiredMode = Schema.RequiredMode.REQUIRED)
            double grossM3
    ) {}
}
