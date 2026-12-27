package tn.aquawise.environment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

@RestController
public class Controller {
    private final PlotEnvironment environments;
    private final tn.aquawise.environment.alerts.OwnerBackfill backfill;
    private final FarmDirectory farms;
    private final DiscoveryClient discovery;
    private final RestClient helloClient;

    public Controller(PlotEnvironment environments, FarmDirectory farms, DiscoveryClient discovery,
                      tn.aquawise.environment.alerts.OwnerBackfill backfill) {
        this.environments = environments;
        this.backfill = backfill;
        this.farms = farms;
        this.discovery = discovery;
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(2000);
        requestFactory.setReadTimeout(2000);
        this.helloClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    @GetMapping("/hello")
    @Operation(tags = {"Service check"}, summary = "Check that MS2 is running")
    public String hello() {
        return "Hello from MS2";
    }

    @GetMapping("/api/v1/environment/connections/{module}")
    @Operation(tags = {"Service communication"}, summary = "Call another microservice's real Hello endpoint",
            description = "MS2 discovers the selected service in Eureka and calls it over HTTP. The target must be running.",
            servers = @Server(url = "/ms2"))
    public Map<String, String> connection(
            @Parameter(schema = @io.swagger.v3.oas.annotations.media.Schema(
                    allowableValues = {"MS1", "MS3", "MS4", "MS5", "MS6"})) @PathVariable String module) {
        var serviceIds = Map.of("MS1", "ms1-farm-plot", "MS3", "ms3-crop-suitability",
                "MS4", "ms4-water-demand", "MS5", "ms5-water-budget", "MS6", "ms6-irrigation-journal");
        String serviceId = serviceIds.get(module);
        if (serviceId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose MS1, MS3, MS4, MS5 or MS6");
        }
        var instances = discovery.getInstances(serviceId);
        if (instances.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, serviceId + " is not registered in Eureka");
        }
        String targetUrl = instances.get(0).getUri().resolve("/hello").toString();
        try {
            String response = helloClient.get().uri(targetUrl).retrieve().body(String.class);
            if (response == null || response.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The target returned an empty Hello response");
            }
            return Map.of("caller", "ms2-agro-environment", "target", serviceId,
                    "targetUrl", targetUrl, "response", response);
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, serviceId + " could not be reached", error);
        }
    }

    @Operation(tags = {"Environment"}, summary = "Get weather, climate and soil of a plot, with sources",
            description = "Demonstration plots return labelled fixtures. For an MS1 plot, MS1 checks the owner, Open-Meteo gives the weather and unknown soil stays null.",
            servers = @Server(url = "/ms2"))
    @GetMapping("/api/v1/environment/plots/{id}")
    public EnvironmentService.EnvironmentResponse environment(
            @Parameter(description = "MS1 plot UUID, or a demonstration plot",
                    example = "11111111-1111-4111-8111-111111111111") @PathVariable("id") UUID id) {
        return environments.find(id);
    }

    @Operation(tags = {"Farms"}, summary = "List the demonstration farms and your own MS1 plots", servers = @Server(url = "/ms2"))
    @GetMapping("/api/v1/environment/farms")
    public java.util.List<FarmDirectory.FarmReference> farms() {
        backfill.claimFor(CurrentUser.id());
        return farms.findAll();
    }

    @Operation(tags = {"Environment"}, summary = "Get weather, climate and soil for one farm or plot of the list", servers = @Server(url = "/ms2"))
    @GetMapping("/api/v1/environment/farms/{farmId}/weather")
    public EnvironmentService.EnvironmentResponse farmWeather(@PathVariable UUID farmId) {
        return environments.find(farms.findById(farmId).plotId());
    }
}
