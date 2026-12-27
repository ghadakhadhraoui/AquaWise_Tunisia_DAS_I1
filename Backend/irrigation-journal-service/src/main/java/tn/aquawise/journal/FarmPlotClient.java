package tn.aquawise.journal;

import java.util.UUID;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "${MS1_SERVICE_NAME:ms1-farm-plot}")
public interface FarmPlotClient {
    @GetMapping("/internal/plots/{plotId}/access")
    PlotAccess check(@PathVariable("plotId") UUID plotId,
                     @RequestHeader("Authorization") String authorization);
    record PlotAccess(UUID plotId, UUID farmId, String ownerSub, boolean allowed,
                      java.math.BigDecimal latitude, java.math.BigDecimal longitude) {}
}