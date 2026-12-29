package tn.aquawise.waterdemand.client.ms1;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.math.BigDecimal;
import java.util.UUID;

/** MS1 Farm and Plot Management, found in Eureka by its name. MS1 checks that the token owns the plot. */
@FeignClient(name = "ms1-farm-plot", contextId = "ms1-farm-plot")
public interface FarmPlotClient {

    @GetMapping("/api/v1/plots/{plotId}")
    PlotDetails getPlot(@PathVariable("plotId") UUID plotId, @RequestHeader("Authorization") String authorization);

    @GetMapping("/internal/plots/{plotId}/access")
    PlotAccess checkPlotAccess(@PathVariable("plotId") UUID plotId, @RequestHeader("Authorization") String authorization);

    /** Identifiers stay text so that MS4 can refuse anything that is not a canonical UUID. */
    record PlotDetails(String id, String farmId, BigDecimal areaM2, BigDecimal latitude, BigDecimal longitude,
                       String irrigationMethod, BigDecimal efficiencyFraction, String efficiencyKind,
                       Boolean demoData) {}

    record PlotAccess(UUID plotId, UUID farmId, String ownerSub, boolean allowed, double areaM2,
                      BigDecimal latitude, BigDecimal longitude) {}
}
