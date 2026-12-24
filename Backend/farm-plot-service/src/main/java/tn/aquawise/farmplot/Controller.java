
package tn.aquawise.farmplot;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;

import tn.aquawise.farmplot.entity.Farm;
import tn.aquawise.farmplot.service.FarmService;
import tn.aquawise.farmplot.client.AgroEnvironmentClient;

import java.util.List;

@RestController
@RequestMapping("/farms")
@io.swagger.v3.oas.annotations.security.SecurityScheme(name="bearerAuth",
        type=io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP, scheme="bearer", bearerFormat="JWT")
@OpenAPIDefinition(
        security = @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearerAuth"),
        info = @Info(
                title = "AquaWise Farm and Plot Management API",
                version = "1.0",
                description = "MS1 - Farm and Plot Management Microservice"
        ),
        servers = {
                @Server(
                        url = "/ms1",
                        description = "AquaWise API Gateway"
                )
        }
)
public class Controller {

    private final FarmService farmService;
    private final AgroEnvironmentClient agroEnvironmentClient;

    public Controller(
            FarmService farmService,
            AgroEnvironmentClient agroEnvironmentClient) {
        this.farmService = farmService;
        this.agroEnvironmentClient = agroEnvironmentClient;
    }

    @GetMapping("/hello")
    public String hello() {
        return "Hello from AquaWise MS1 - Farm and Plot Management!";
    }

    // Synchronous communication with MS2 using OpenFeign
    @GetMapping("/test-ms2")
    public String testMS2Communication() {
        try { return agroEnvironmentClient.getHelloFromMS2(); }
        catch (feign.FeignException e) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "MS2 unavailable");
        }
    }

    @PostMapping
    public ResponseEntity<Farm> createFarm(@jakarta.validation.Valid @RequestBody Farm farm) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(farmService.createFarm(farm));
    }

    @GetMapping
    public List<Farm> getAllFarms() {
        return farmService.getAllFarms();
    }

    @GetMapping("/{id}")
    public Farm getFarmById(@PathVariable Long id) {
        return farmService.getFarmById(id);
    }

    @PutMapping("/{id}")
    public Farm updateFarm(
            @PathVariable Long id,
            @jakarta.validation.Valid @RequestBody Farm farm) {
        return farmService.updateFarm(id, farm);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFarm(@PathVariable Long id) {
        farmService.deleteFarm(id);
        return ResponseEntity.noContent().build();
    }
}
