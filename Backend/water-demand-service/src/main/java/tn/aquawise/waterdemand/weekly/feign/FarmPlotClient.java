package tn.aquawise.waterdemand.weekly.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.math.BigDecimal;
import java.util.UUID;

@FeignClient(name = "ms1-farm-plot", contextId = "weekly-farm")
interface FarmPlotClient {
    @GetMapping("/api/v1/plots/{plotId}")
    PlotDetails getPlot(@PathVariable("plotId") UUID plotId, @RequestHeader("Authorization") String authorization);

    record PlotDetails(String id, String farmId, BigDecimal areaM2, BigDecimal latitude, BigDecimal longitude,
                       String irrigationMethod, BigDecimal efficiencyFraction, String efficiencyKind,
                       Boolean demoData) {}
}
