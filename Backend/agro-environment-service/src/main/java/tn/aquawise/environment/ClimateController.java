package tn.aquawise.environment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
class ClimateController {
    private final ClimateService climate;

    ClimateController(ClimateService climate) { this.climate = climate; }

    @Operation(tags = {"Climate"}, summary = "Low, typical and high months of the last ten years",
            description = "Second smallest, middle and second largest monthly totals. Past years, not a prediction.",
            servers = @Server(url = "/ms2"))
    @GetMapping("/api/v1/climate/historical")
    ClimateService.Climate historical(@RequestParam("lat") BigDecimal latitude, @RequestParam("lon") BigDecimal longitude,
                                      @RequestParam(name = "from", defaultValue = "1") int from,
                                      @RequestParam(name = "to", defaultValue = "12") int to) {
        return climate.historical(latitude, longitude, from, to);
    }
}
