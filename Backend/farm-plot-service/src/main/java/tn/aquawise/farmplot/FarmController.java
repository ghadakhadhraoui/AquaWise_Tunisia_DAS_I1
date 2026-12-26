package tn.aquawise.farmplot;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;

import tn.aquawise.farmplot.dto.FarmRequest;
import tn.aquawise.farmplot.dto.FarmResponse;
import tn.aquawise.farmplot.service.FarmService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/farms")
public class FarmController {

    private final FarmService farmService;

    public FarmController(FarmService farmService) {
        this.farmService = farmService;
    }

    // Create a farm for the authenticated user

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

    @GetMapping
    public List<FarmResponse> getAllFarms(
            @AuthenticationPrincipal Jwt jwt) {

        return farmService.getAllFarmsV1(
                jwt.getSubject()
        );
    }
}