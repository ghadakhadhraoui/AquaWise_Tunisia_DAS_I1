package tn.aquawise.waterdemand.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.aquawise.waterdemand.dto.response.WaterDemandPreviewResponse;
import tn.aquawise.waterdemand.service.WaterDemandPreviewService;

@Tag(name = "Water demand preview")
@RestController
@RequestMapping("/api/v1/water-estimates")
public class WaterDemandController {

    private final WaterDemandPreviewService previews;

    public WaterDemandController(WaterDemandPreviewService previews) {
        this.previews = previews;
    }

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
                                    schema = @Schema(implementation = WaterDemandPreviewResponse.class))),
                    @ApiResponse(responseCode = "400",
                            description = "A required input is missing, malformed, non-finite or out of range, or the calculation exceeds the supported numeric range.",
                            content = @Content(mediaType = "application/json",
                                    examples = @ExampleObject(name = "Invalid input", value = """
                                            {"type":"about:blank","title":"Bad Request","status":400,
                                             "detail":"Efficiency must be greater than 0 and at most 1.",
                                             "instance":"/api/v1/water-estimates/preview"}
                                            """))),
                    @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token", content = @Content),
                    @ApiResponse(responseCode = "403", description = "The token has no farmer role", content = @Content)
            })
    @GetMapping("/preview")
    public WaterDemandPreviewResponse preview(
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
        return previews.preview(et0, kc, areaM2, efficiency);
    }
}
