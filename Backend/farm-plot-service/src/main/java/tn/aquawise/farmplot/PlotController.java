package tn.aquawise.farmplot;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;

import tn.aquawise.farmplot.dto.ArchiveRequest;
import tn.aquawise.farmplot.dto.IrrigationSetupRequest;
import tn.aquawise.farmplot.dto.PlotRequest;
import tn.aquawise.farmplot.dto.PlotResponse;
import tn.aquawise.farmplot.service.PlotService;

import java.util.List;
import java.util.UUID;

@ApiResponse(responseCode = "400", description = "INVALID_REQUEST: a field or an identifier is wrong", content = @Content)
@ApiResponse(responseCode = "401", description = "Missing or invalid token", content = @Content)
@ApiResponse(responseCode = "403", description = "Not a farmer, or the land of another farmer", content = @Content)
@RestController
@RequestMapping("/api/v1")
public class PlotController {

    private final PlotService plotService;

    public PlotController(PlotService plotService) {
        this.plotService = plotService;
    }

    // Create a plot inside an owned farm

    @Operation(summary = "Add a plot to your farm")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Farm or plot not found", content = @Content)
    @ApiResponse(responseCode = "409", description = "PLOT_AREA_EXCEEDS_FARM: the plots would be larger than the farm", content = @Content)
    @PostMapping("/farms/{farmId}/plots")
    public ResponseEntity<PlotResponse> createPlot(
            @PathVariable("farmId") UUID farmId,
            @RequestBody PlotRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(plotService.createPlot(
                        farmId,
                        request,
                        jwt.getSubject()
                ));
    }

    // Retrieve an owned plot by UUID

    @Operation(summary = "Read one of your plots")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Farm or plot not found", content = @Content)
    @GetMapping("/plots/{plotId}")
    public PlotResponse getPlotById(
            @PathVariable("plotId") UUID plotId,
            @AuthenticationPrincipal Jwt jwt) {

        return plotService.getPlotById(
                plotId,
                jwt.getSubject()
        );
    }

    // Retrieve all plots belonging to an owned farm

    @Operation(summary = "List the plots of your farm, archived ones included")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Farm or plot not found", content = @Content)
    @GetMapping("/farms/{farmId}/plots")
    public List<PlotResponse> getPlotsByFarm(
            @PathVariable("farmId") UUID farmId,
            @AuthenticationPrincipal Jwt jwt) {

        return plotService.getPlotsByFarm(
                farmId,
                jwt.getSubject()
        );
    }

    // Archive or restore an owned plot. Plots are never deleted: other services keep their ID.
    @Operation(summary = "Archive or restore a plot. Plots are never deleted")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Farm or plot not found", content = @Content)
    @PatchMapping("/plots/{plotId}/archived")
    public PlotResponse setArchived(
            @PathVariable("plotId") UUID plotId,
            @RequestBody ArchiveRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        return plotService.setArchived(
                plotId,
                request.archived(),
                jwt.getSubject()
        );
    }

    // Update irrigation settings of an owned plot

    @Operation(summary = "Replace the irrigation method, efficiency and flow. A missing field is erased")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Farm or plot not found", content = @Content)
    @PutMapping("/plots/{plotId}/irrigation-setup")
    public PlotResponse updateIrrigationSetup(
            @PathVariable("plotId") UUID plotId,
            @RequestBody IrrigationSetupRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        return plotService.updateIrrigationSetup(
                plotId,
                request,
                jwt.getSubject()
        );
    }
}