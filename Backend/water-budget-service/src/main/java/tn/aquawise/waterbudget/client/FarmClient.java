package tn.aquawise.waterbudget.client;

import java.util.UUID;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "ms1-farm-plot")
public interface FarmClient {
    @GetMapping("/internal/farms/{farmId}/access")
    FarmAccess access(@PathVariable("farmId") UUID farmId, @RequestHeader("Authorization") String authorization);

    record FarmAccess(UUID farmId, String ownerSub, boolean allowed) {}
}
