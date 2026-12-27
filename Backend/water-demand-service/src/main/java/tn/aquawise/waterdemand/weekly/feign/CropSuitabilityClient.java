package tn.aquawise.waterdemand.weekly.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@FeignClient(name = "ms3-crop-suitability", contextId = "weekly-crop")
interface CropSuitabilityClient {
    @GetMapping("/internal/plantings/{id}/kc")
    PlantingKc getKc(@PathVariable("id") UUID id, @RequestParam("from") String from,
                     @RequestParam("to") String to, @RequestHeader("Authorization") String authorization);

    record PlantingKc(String plantingId, String plotId, String farmId, String cropCode, Integer profileVersion,
                      String source, List<KcDay> days, Boolean demoData) {}
    record KcDay(LocalDate date, String stage, BigDecimal kc) {}
}
