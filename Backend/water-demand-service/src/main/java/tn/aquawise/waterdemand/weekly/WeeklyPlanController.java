package tn.aquawise.waterdemand.weekly;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/water-estimates/week")
@ApiResponse(responseCode = "400", description = "Malformed UUID, invalid date or day count",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = WeeklyPlan.Error.class)))
@ApiResponse(responseCode = "401", description = "Authenticated owner principal required",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = WeeklyPlan.Error.class)))
@ApiResponse(responseCode = "403", description = "Owner access denied",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = WeeklyPlan.Error.class)))
@ApiResponse(responseCode = "404", description = "Requested resource was not found",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = WeeklyPlan.Error.class)))
class WeeklyPlanController {
    private final WeeklyPlanService plans;

    WeeklyPlanController(WeeklyPlanService plans) {
        this.plans = plans;
    }

    @Operation(summary = "Calculate and save a water plan for one to seven days",
            description = """
                    Uses daily provider inputs and saves the plan and all dates atomically.
                    Recomputing the same owner's planting and start date creates a new revision of the same plan.
                    Rainfall is reported as context. Unknown efficiency yields null gross volumes.
                    Requires an authenticated principal and configured providers. Fixture results carry demoData=true.
                    """)
    @ApiResponse(responseCode = "201", description = "Plan revision saved")
    @ApiResponse(responseCode = "409", description = "Plan revision limit reached",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = WeeklyPlan.Error.class)))
    @ApiResponse(responseCode = "422", description = "Required provider data is missing or invalid",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = WeeklyPlan.Error.class)))
    @ApiResponse(responseCode = "503", description = "Required data provider unavailable",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = WeeklyPlan.Error.class)))
    @PostMapping
    public ResponseEntity<WeeklyPlan> create(@RequestBody WeeklyPlan.Request request, Principal principal) {
        WeeklyPlan plan = plans.create(owner(principal), request);
        return ResponseEntity.created(UriComponentsBuilder
                        .fromPath("/api/v1/water-estimates/week/{planId}").buildAndExpand(plan.planId()).toUri())
                .body(plan);
    }

    @Operation(summary = "Get the latest revision of an owned weekly water plan",
            description = "Reads stored inputs and daily estimates without calling providers.")
    @ApiResponse(responseCode = "200", description = "Latest saved revision")
    @GetMapping("/{planId}")
    public WeeklyPlan get(@PathVariable UUID planId, Principal principal) {
        return plans.get(owner(principal), planId);
    }

    @Operation(summary = "List the latest revision of your weekly plans for one plot")
    @ApiResponse(responseCode = "200", description = "Newest start date first; empty when there is no plan")
    @GetMapping
    public java.util.List<WeeklyPlan> list(@org.springframework.web.bind.annotation.RequestParam("plotId") UUID plotId, Principal principal) {
        return plans.ofPlot(owner(principal), plotId);
    }

    private static String owner(Principal principal) {
        String subject = principal == null ? null : principal.getName();
        if (subject == null || subject.isBlank() || subject.length() > 255) {
            throw new WeeklyPlanException(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED",
                    "An authenticated owner is required.");
        }
        return subject;
    }
}
