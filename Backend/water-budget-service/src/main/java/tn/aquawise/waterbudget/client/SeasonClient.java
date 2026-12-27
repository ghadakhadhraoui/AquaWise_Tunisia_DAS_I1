package tn.aquawise.waterbudget.client;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "ms4-water-demand", contextId = "season-demand")
public interface SeasonClient {
    @PostMapping("/internal/water-estimates/season")
    Season season(@RequestBody Request request, @RequestHeader("Authorization") String authorization);

    record Request(UUID plantingId, String scenario, String fromMonth, int months) {}
    record Season(UUID plantingId, UUID plotId, UUID farmId, String cropCode, String climateSource, boolean demoData, List<Month> months) {}
    record Month(String month, int seasonDays, BigDecimal cropUseM3, BigDecimal grossM3) {}
}
