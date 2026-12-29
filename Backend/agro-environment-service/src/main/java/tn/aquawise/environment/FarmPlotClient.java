package tn.aquawise.environment;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** MS1 keeps the farms and plots, and checks who owns them. */
@FeignClient(name = "ms1-farm-plot")
interface FarmPlotClient {
    @GetMapping("/api/v1/farms")
    List<Farm> farms(@RequestHeader("Authorization") String token);

    @GetMapping("/api/v1/farms/{farmId}/plots")
    List<Plot> plots(@PathVariable("farmId") UUID farmId, @RequestHeader("Authorization") String token);

    @GetMapping("/api/v1/plots/{plotId}")
    Plot plot(@PathVariable("plotId") UUID plotId, @RequestHeader("Authorization") String token);

    @GetMapping("/internal/monitoring/{id}")
    Plot monitor(@PathVariable("id") UUID id, @RequestHeader("X-Monitor-Key") String key,
                 @RequestHeader("X-Plot-Owner") String owner);

    record Farm(UUID id, String name) { }
    record Plot(UUID id, UUID farmId, String name, BigDecimal latitude, BigDecimal longitude, boolean archived) { }
}
