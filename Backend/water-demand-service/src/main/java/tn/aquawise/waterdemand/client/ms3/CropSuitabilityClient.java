package tn.aquawise.waterdemand.client.ms3;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** MS3 Crop Suitability and Plantings. MS3 checks that the token owns the planting. */
@FeignClient(name = "ms3-crop-suitability", contextId = "ms3-crop-suitability")
public interface CropSuitabilityClient {

    @GetMapping("/internal/plantings/{id}")
    PlantingSeason getPlanting(@PathVariable("id") UUID plantingId, @RequestHeader("Authorization") String authorization);

    /** One Kc per day from 'from' to 'to' (ISO dates, both included). */
    @GetMapping("/internal/plantings/{id}/kc")
    PlantingKc getDailyKc(@PathVariable("id") UUID plantingId, @RequestParam("from") String from,
                          @RequestParam("to") String to, @RequestHeader("Authorization") String authorization);

    record PlantingSeason(UUID plantingId, UUID plotId, UUID farmId, String cropCode, String status,
                          LocalDate firstDay, LocalDate lastDay) {}

    /** Identifiers stay text so that MS4 can refuse anything that is not a canonical UUID. */
    record PlantingKc(String plantingId, String plotId, String farmId, String cropCode, Integer profileVersion,
                      String source, List<KcDay> days, Boolean demoData) {}

    record KcDay(LocalDate date, String stage, BigDecimal kc) {}
}
