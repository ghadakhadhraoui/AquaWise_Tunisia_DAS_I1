package tn.aquawise.farmplot;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;

import tn.aquawise.farmplot.dto.FarmRequest;
import tn.aquawise.farmplot.dto.FarmResponse;
import tn.aquawise.farmplot.service.FarmService;

import java.util.List;

@ApiResponse(responseCode = "400", description = "INVALID_REQUEST: a field or an identifier is wrong", content = @Content)
@ApiResponse(responseCode = "401", description = "Missing or invalid token", content = @Content)
@ApiResponse(responseCode = "403", description = "Not a farmer, or the land of another farmer", content = @Content)
@RestController
@RequestMapping("/api/v1/farms")
public class FarmController {

    private final FarmService farmService;

    public FarmController(FarmService farmService) {
        this.farmService = farmService;
    }

    // Create a farm for the authenticated user

    @Operation(summary = "Create a farm")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @PostMapping
    public ResponseEntity<FarmResponse> createFarm(
            @RequestBody FarmRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(farmService.createFarmV1(
                        request,
                        jwt.getSubject()
                ));
    }

    // Retrieve farms belonging to the authenticated user

    @Operation(summary = "List your farms")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    public List<FarmResponse> getAllFarms(
            @AuthenticationPrincipal Jwt jwt) {

        return farmService.getAllFarmsV1(
                jwt.getSubject()
        );
    }
}