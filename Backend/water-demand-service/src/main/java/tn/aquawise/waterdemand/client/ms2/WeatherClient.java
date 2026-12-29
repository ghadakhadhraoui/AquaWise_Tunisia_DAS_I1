package tn.aquawise.waterdemand.client.ms2;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** MS2 Agro-Environment: daily forecast (ET0 and rain). Timeout in application.properties (ms2-weather). */
@FeignClient(name = "ms2-agro-environment", contextId = "ms2-weather")
public interface WeatherClient {

    /** from and to are ISO dates, both included. */
    @GetMapping("/internal/weather/daily")
    DailyWeather getDailyWeather(@RequestParam("lat") BigDecimal latitude, @RequestParam("lon") BigDecimal longitude,
                                 @RequestParam("from") String from, @RequestParam("to") String to,
                                 @RequestHeader("Authorization") String authorization);

    record DailyWeather(BigDecimal latitude, BigDecimal longitude, String provider, Instant fetchedAt,
                        Boolean stale, Boolean demoData, List<WeatherDay> days) {}

    /** et0Mm and rainMm in mm/day. dataKind is FORECAST for a forecast day. */
    record WeatherDay(LocalDate date, BigDecimal et0Mm, BigDecimal rainMm, String dataKind) {}
}
