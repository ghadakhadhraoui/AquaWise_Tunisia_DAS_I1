package tn.aquawise.waterdemand.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.aquawise.waterdemand.dto.request.WaterPlanRequest;
import tn.aquawise.waterdemand.dto.response.WaterPlanResponse;
import tn.aquawise.waterdemand.service.WaterPlanService;

@Tag(name = "One-day water plan")
@RestController
public class WaterPlanController {
    private final WaterPlanService plans;

    public WaterPlanController(WaterPlanService plans) {
        this.plans = plans;
    }

    @Operation(summary = "Save one day of water for an owned plot",
            description = """
                    MS1 checks that the plot belongs to the token owner and gives its area and coordinates.
                    Without et0, MS4 asks MS2 for the forecast ET0 of that day. Publishes water.plan.created.
                    Errors use the Spring ProblemDetail format (field "detail").""")
    @ApiResponse(responseCode = "201", description = "Plan saved")
    @ApiResponse(responseCode = "400", description = "Invalid body, or no MS2 forecast for this date", content = @Content)
    @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not a farmer, or not the owner of the plot", content = @Content)
    @ApiResponse(responseCode = "404", description = "Unknown plot in MS1", content = @Content)
    @ApiResponse(responseCode = "409", description = "The plot has no coordinates: enter ET0", content = @Content)
    @ApiResponse(responseCode = "503", description = "MS1 or MS2 is unavailable", content = @Content)
    @PostMapping("/api/v1/water-plans")
    @ResponseStatus(HttpStatus.CREATED)
    public WaterPlanResponse create(@Valid @RequestBody WaterPlanRequest request,
                                    @Parameter(hidden = true) @RequestHeader("Authorization") String token) {
        return plans.create(request, token);
    }
}
