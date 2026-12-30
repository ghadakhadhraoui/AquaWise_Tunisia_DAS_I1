package tn.aquawise.waterbudget.controller;

import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.waterbudget.client.WaterDemandClient;

@RestController
@RequestMapping("/api/water-budget")
@io.swagger.v3.oas.annotations.responses.ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request", content = @io.swagger.v3.oas.annotations.media.Content),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Missing or invalid token", content = @io.swagger.v3.oas.annotations.media.Content),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Access denied", content = @io.swagger.v3.oas.annotations.media.Content),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "Another service is unavailable", content = @io.swagger.v3.oas.annotations.media.Content)
})
@Tag(name = "Water Budget", description = "Besoin en eau calcule par MS4")
public class BudgetController {

    private final WaterDemandClient client;

    public BudgetController(WaterDemandClient client) {
        this.client = client;
    }

    @Operation(summary = "Besoin en eau d'un jour (appel OpenFeign vers MS4)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping("/daily-need")
    public WaterDemandClient.WaterDemandResponse dailyNeed(@RequestParam("et0") double et0,
                                                           @RequestParam("kc") double kc,
                                                           @RequestParam("areaM2") double areaM2,
                                                           @RequestParam("efficiency") double efficiency,
                                                           @Parameter(hidden = true)
                                                           @RequestHeader("Authorization") String authorization) {
        try {
            return client.preview(et0, kc, areaM2, efficiency, authorization);
        } catch (FeignException e) {
            switch (e.status()) {
                case 400 -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valeurs refusees par MS4");
                case 401 -> throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token refuse par MS4");
                case 403 -> throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acces refuse par MS4");
                default -> throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "MS4 est indisponible");
            }
        }
    }
}
