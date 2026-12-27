package tn.aquawise.journal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

/** Weather of past days, from MS2. It is context for the farmer, never the cause of a difference. */
@FeignClient(name = "ms2-agro-environment")
public interface WeatherClient {
    @GetMapping("/internal/weather/daily")
    Weather daily(@RequestParam("lat") BigDecimal latitude, @RequestParam("lon") BigDecimal longitude,
                  @RequestParam("from") String from, @RequestParam("to") String to,
                  @RequestHeader("Authorization") String authorization);
    record Weather(String provider, boolean demoData, List<Day> days) {}
    record Day(LocalDate date, BigDecimal et0Mm, BigDecimal rainMm, String dataKind) {}
}
