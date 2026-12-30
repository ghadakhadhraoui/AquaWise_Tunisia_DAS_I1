package tn.aquawise.waterdemand.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import tn.aquawise.waterdemand.dto.request.SaveSeasonRequest;
import tn.aquawise.waterdemand.dto.response.ApiError;
import tn.aquawise.waterdemand.dto.response.SavedSeasonResponse;
import tn.aquawise.waterdemand.dto.response.SeasonComparisonResponse;
import tn.aquawise.waterdemand.dto.response.SeasonSummaryResponse;
import tn.aquawise.waterdemand.service.SeasonalHistoryService;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

/** The seasonal estimates saved by a farmer. SeasonEstimateController is the other one: internal, for MS5, no saving. */
@Tag(name = "Seasonal estimate history")
@RestController
@RequestMapping("/api/v1/water-estimates/season")
@ApiResponse(responseCode = "400", description = "Malformed UUID or month, 1 to 12 months not respected, or a missing value",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "401", description = "Missing or invalid bearer token",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "403", description = "Not a farmer, or not the owner",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
public class SeasonalEstimateController {
    private final SeasonalHistoryService history;

    public SeasonalEstimateController(SeasonalHistoryService history) {
        this.history = history;
    }

    @Operation(summary = "Calculate a season and save it in your history",
            description = """
                    MS4 reads the crop (MS3), the plot (MS1) and the past climate (MS2) once, calculates LOW, TYPICAL
                    and HIGH, and saves them together with their inputs. For each month:
                    et0Mm = pastMonthEt0Mm × seasonDays / daysInMonth; etcMm = et0Mm × meanKc;
                    cropUseM3 = etcMm × areaM2 / 1000; grossM3 = cropUseM3 / efficiency (null when it is unknown).
                    The body gives only the planting, the period and a label: owner, results or climate values are ignored.
                    Saving exactly the same estimate again returns the saved one (200) and keeps its label.
                    A deleted estimate comes back with the same id (201).""")
    @ApiResponse(responseCode = "201", description = "Saved, or brought back after a delete")
    @ApiResponse(responseCode = "200", description = "Already in your history: nothing new was saved")
    @ApiResponse(responseCode = "404", description = "Unknown planting or plot",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "422", description = "A value needed for the calculation is missing or inconsistent",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class),
                    examples = @ExampleObject(name = "Missing Kc", value = """
                            {"code":"KC_MISSING","message":"No Kc for one or more days.","missing":["kc 2027-07-06"]}
                            """)))
    @ApiResponse(responseCode = "503", description = "MS1, MS2 or MS3 is unavailable: nothing was saved",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
    @PostMapping
    public ResponseEntity<SavedSeasonResponse> save(@RequestBody SaveSeasonRequest request, Principal principal,
                                                    @Parameter(hidden = true) @RequestHeader("Authorization") String token) {
        var result = history.save(WeeklyPlanController.owner(principal), request, token);
        var location = UriComponentsBuilder.fromPath("/api/v1/water-estimates/season/{id}")
                .buildAndExpand(result.estimate().id()).toUri();
        return ResponseEntity.status(result.newlySaved() ? HttpStatus.CREATED : HttpStatus.OK)
                .location(location).body(result.estimate());
    }

    @Operation(summary = "List your saved seasonal estimates for one plot",
            description = "Newest first, at most 100, with the totals of each scenario. Reads only the MS4 database.")
    @ApiResponse(responseCode = "200", description = "Empty when nothing is saved for this plot")
    @GetMapping
    public List<SeasonSummaryResponse> list(@RequestParam("plotId") UUID plotId, Principal principal) {
        return history.ofPlot(WeeklyPlanController.owner(principal), plotId);
    }

    @Operation(summary = "Get a saved seasonal estimate with its inputs and its three scenarios",
            description = "Reads only the MS4 database: it works after the harvest and when MS1, MS2 or MS3 is stopped.")
    @ApiResponse(responseCode = "200", description = "The values as they were saved")
    @ApiResponse(responseCode = "404", description = "Unknown or deleted estimate",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/{id}")
    public SavedSeasonResponse get(@PathVariable UUID id, Principal principal) {
        return history.get(WeeklyPlanController.owner(principal), id);
    }

    @Operation(summary = "Compare two of your saved seasonal estimates",
            description = """
                    Both must be of the same plot, with the same method, both real or both demonstration data, and with at
                    least one calendar month in common (July 2027 is compared with July 2028). Every change is second minus
                    first. An unknown volume stays null. The changed inputs are listed as facts, not as a proven cause.""")
    @ApiResponse(responseCode = "200", description = "Differences and changed inputs")
    @ApiResponse(responseCode = "404", description = "One of the estimates is unknown or deleted",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "422", description = "The two estimates are not compatible",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
    @GetMapping("/compare")
    public SeasonComparisonResponse compare(@RequestParam("first") UUID first, @RequestParam("second") UUID second,
                                            Principal principal) {
        return history.compare(WeeklyPlanController.owner(principal), first, second);
    }

    @Operation(summary = "Delete a saved seasonal estimate",
            description = "Soft delete: the API no longer returns it (404), but its rows stay in the database.")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "Unknown or already deleted estimate",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiError.class)))
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, Principal principal) {
        history.delete(WeeklyPlanController.owner(principal), id);
    }
}
