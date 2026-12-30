package tn.aquawise.waterdemand.client.ms2;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** MS2 Agro-Environment: monthly ET0 of the last ten years. Slow the first time (ms2-climate timeout). */
@FeignClient(name = "ms2-agro-environment", contextId = "ms2-climate")
public interface ClimateClient {

    @GetMapping("/api/v1/climate/historical")
    Climate getHistoricalClimate(@RequestParam("lat") BigDecimal latitude, @RequestParam("lon") BigDecimal longitude,
                                 @RequestHeader("Authorization") String authorization);

    /** computedAt: when MS2 built this summary. MS2 replaces it with newer years, so a saved estimate keeps a copy. */
    record Climate(String provider, Integer fromYear, Integer toYear, Instant computedAt, Boolean demoData,
                   List<Month> months) {}

    /** Monthly totals in mm: second smallest, middle and second largest of ten years. */
    record Month(int month, BigDecimal et0LowMm, BigDecimal et0TypicalMm, BigDecimal et0HighMm) {}
}
