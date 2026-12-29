package tn.aquawise.waterdemand.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import tn.aquawise.waterdemand.dto.request.WeeklyPlanRequest;
import tn.aquawise.waterdemand.dto.request.WeeklyPlanUpdateRequest;
import tn.aquawise.waterdemand.dto.response.ApiError;
import tn.aquawise.waterdemand.dto.response.WeeklyPlanResponse;
import tn.aquawise.waterdemand.exception.ApiException;
import tn.aquawise.waterdemand.service.WeeklyPlanService;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@Tag(name = "Weekly water plans")
@RestController
@RequestMapping("/api/v1/water-estimates/week")
@ApiResponse(responseCode = "400", description = "Malformed UUID, invalid date or day count",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "401", description = "Missing or invalid bearer token",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "403", description = "Not a farmer, or not the owner of the plan",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "404", description = "Requested resource was not found",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
public class WeeklyPlanController {
    private final WeeklyPlanService plans;

    public WeeklyPlanController(WeeklyPlanService plans) {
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
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "422", description = "Required provider data is missing or invalid",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "503", description = "Required data provider unavailable",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
    @PostMapping
    public ResponseEntity<WeeklyPlanResponse> create(@RequestBody WeeklyPlanRequest request, Principal principal) {
        WeeklyPlanResponse plan = plans.create(owner(principal), request);
        return ResponseEntity.created(UriComponentsBuilder
                        .fromPath("/api/v1/water-estimates/week/{planId}").buildAndExpand(plan.planId()).toUri())
                .body(plan);
    }

    @Operation(summary = "Get the latest revision of an owned weekly water plan",
            description = "Reads stored inputs and daily estimates without calling providers.")
    @ApiResponse(responseCode = "200", description = "Latest saved revision")
    @GetMapping("/{planId}")
    public WeeklyPlanResponse get(@PathVariable UUID planId, Principal principal) {
        return plans.get(owner(principal), planId);
    }

    @Operation(summary = "List the latest revision of your weekly plans for one plot")
    @ApiResponse(responseCode = "200", description = "Newest start date first; empty when there is no plan")
    @GetMapping
    public List<WeeklyPlanResponse> list(@RequestParam("plotId") UUID plotId, Principal principal) {
        return plans.ofPlot(owner(principal), plotId);
    }

    @Operation(summary = "Get every revision of an owned weekly water plan",
            description = "Oldest first. Revisions are never changed or removed, even after a delete.")
    @ApiResponse(responseCode = "200", description = "All saved revisions")
    @GetMapping("/{planId}/revisions")
    public List<WeeklyPlanResponse> revisions(@PathVariable UUID planId, Principal principal) {
        return plans.revisions(owner(principal), planId);
    }

    @Operation(summary = "Calculate an owned plan again (new revision)",
            description = """
                    Asks MS3, MS1 and MS2 again (new forecast, new efficiency) and saves the result as the next
                    revision of the same plan. The planting and the start date never change; only the day count can.
                    Publishes water.plan.revised.""")
    @ApiResponse(responseCode = "200", description = "New revision saved")
    @ApiResponse(responseCode = "422", description = "Required provider data is missing or invalid",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "503", description = "Required data provider unavailable",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
    @PutMapping("/{planId}")
    public WeeklyPlanResponse update(@PathVariable UUID planId, @RequestBody WeeklyPlanUpdateRequest request,
                                     Principal principal) {
        return plans.update(owner(principal), planId, request);
    }

    @Operation(summary = "Delete an owned weekly water plan",
            description = """
                    Soft delete: the plan is no longer returned by the API (404), but its revisions stay in the
                    database as history. Publishes water.plan.deleted. Calculating the same planting and start date
                    again (POST) brings the plan back as a new revision.""")
    @ApiResponse(responseCode = "204", description = "Plan deleted")
    @DeleteMapping("/{planId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID planId, Principal principal) {
        plans.delete(owner(principal), planId);
    }

    /** The owner is the "sub" of the token. A header or a body field is never trusted. */
    private static String owner(Principal principal) {
        String subject = principal == null ? null : principal.getName();
        if (subject == null || subject.isBlank() || subject.length() > 255) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED",
                    "An authenticated owner is required.");
        }
        return subject;
    }
}
