package tn.aquawise.waterbudget.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "ms4-water-demand")
public interface WaterDemandClient {

    @GetMapping("/api/v1/water-estimates/preview")
    WaterDemandResponse preview(@RequestParam("et0") double et0,
                                @RequestParam("kc") double kc,
                                @RequestParam("areaM2") double areaM2,
                                @RequestParam("efficiency") double efficiency,
                                @RequestHeader("Authorization") String authorization);

    record WaterDemandResponse(double etcMm, double cropUseM3, double grossM3) {}
}
