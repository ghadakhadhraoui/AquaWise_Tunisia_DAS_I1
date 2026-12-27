package tn.aquawise.waterdemand.weekly.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@FeignClient(name = "ms2-agro-environment", contextId = "weekly-weather")
interface AgroEnvironmentClient {
    @GetMapping("/internal/weather/daily")
    DailyWeather getWeather(@RequestParam("lat") BigDecimal latitude, @RequestParam("lon") BigDecimal longitude,
                            @RequestParam("from") String from, @RequestParam("to") String to,
                            @RequestHeader("Authorization") String authorization);

    record DailyWeather(BigDecimal latitude, BigDecimal longitude, String provider, Instant fetchedAt,
                        Boolean stale, Boolean demoData, List<WeatherDay> days) {}
    record WeatherDay(LocalDate date, BigDecimal et0Mm, BigDecimal rainMm, String dataKind) {}
}
