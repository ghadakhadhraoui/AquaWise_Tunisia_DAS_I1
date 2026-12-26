package tn.aquawise.farmplot;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Hidden;

import tn.aquawise.farmplot.dto.FarmAccessResponse;
import tn.aquawise.farmplot.dto.PlotAccessResponse;
import tn.aquawise.farmplot.service.InternalAccessService;

import java.util.UUID;

@Hidden
@RestController
@RequestMapping("/internal")
public class InternalAccessController {

    private final InternalAccessService internalAccessService;

    public InternalAccessController(
            InternalAccessService internalAccessService) {

        this.internalAccessService = internalAccessService;
    }

    // Verify authenticated user's access to a farm

    @GetMapping("/farms/{farmId}/access")
    public FarmAccessResponse checkFarmAccess(
            @PathVariable("farmId") UUID farmId,
            @AuthenticationPrincipal Jwt jwt) {

        return internalAccessService.checkFarmAccess(
                farmId,
                jwt.getSubject()
        );
    }

    // Verify authenticated user's access to a plot

    @GetMapping("/plots/{plotId}/access")
    public PlotAccessResponse checkPlotAccess(
            @PathVariable("plotId") UUID plotId,
            @AuthenticationPrincipal Jwt jwt) {

        return internalAccessService.checkPlotAccess(
                plotId,
                jwt.getSubject()
        );
    }
}