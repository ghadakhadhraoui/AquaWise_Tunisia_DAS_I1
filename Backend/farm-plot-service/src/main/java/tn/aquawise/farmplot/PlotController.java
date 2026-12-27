package tn.aquawise.farmplot;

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

@RestController
@RequestMapping("/api/v1")
public class PlotController {

    private final PlotService plotService;

    public PlotController(PlotService plotService) {
        this.plotService = plotService;
    }

    // Create a plot inside an owned farm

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