package tn.aquawise.environment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class Controller {
    private final EnvironmentService environmentService;
    private final DemoFarmService farms;

    public Controller(EnvironmentService environmentService, DemoFarmService farms) {
        this.environmentService = environmentService;
        this.farms = farms;
    }

    @GetMapping("/hello")
    public String hello() {
        return "Hello from MS2";
    }

    @Operation(summary = "Get demonstration environmental information for a plot",
            description = "Returns labelled synthetic fixtures, not live or measured environmental data.",
            servers = @Server(url = "/"))
    @GetMapping("/api/v1/environment/plots/{id}")
    public EnvironmentService.EnvironmentResponse environment(
            @Parameter(description = "Demonstration plot UUID",
                    example = "11111111-1111-4111-8111-111111111111") @PathVariable("id") UUID id) {
        return environmentService.findByPlotId(id);
    }

    @Operation(summary = "List temporary demonstration farm references", servers = @Server(url = "/"))
    @GetMapping("/api/v1/environment/farms")
    public java.util.List<DemoFarmService.FarmReference> farms() { return farms.findAll(); }

    @Operation(summary = "Get synthetic weather, climate and soil for a demonstration farm", servers = @Server(url = "/"))
    @GetMapping("/api/v1/environment/farms/{farmId}/weather")
    public EnvironmentService.EnvironmentResponse farmWeather(@PathVariable UUID farmId) {
        return environmentService.findByPlotId(farms.findById(farmId).plotId());
    }
}
