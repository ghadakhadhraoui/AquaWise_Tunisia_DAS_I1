
package tn.aquawise.farmplot;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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

    // Create a plot inside a farm

    @PostMapping("/farms/{farmId}/plots")
    public ResponseEntity<PlotResponse> createPlot(
            @PathVariable("farmId") UUID farmId,
            @RequestBody PlotRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(plotService.createPlot(farmId, request));
    }

    // Retrieve a plot by UUID

    @GetMapping("/plots/{plotId}")
    public PlotResponse getPlotById(
            @PathVariable("plotId") UUID plotId) {

        return plotService.getPlotById(plotId);
    }

    // Retrieve all plots belonging to a farm

    @GetMapping("/farms/{farmId}/plots")
    public List<PlotResponse> getPlotsByFarm(
            @PathVariable("farmId") UUID farmId) {

        return plotService.getPlotsByFarm(farmId);
    }

    // Update irrigation settings

    @PutMapping("/plots/{plotId}/irrigation-setup")
    public PlotResponse updateIrrigationSetup(
            @PathVariable("plotId") UUID plotId,
            @RequestBody IrrigationSetupRequest request) {

        return plotService.updateIrrigationSetup(plotId, request);
    }
}
