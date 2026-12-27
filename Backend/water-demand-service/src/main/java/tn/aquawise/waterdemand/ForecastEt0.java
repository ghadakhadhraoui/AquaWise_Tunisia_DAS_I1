package tn.aquawise.waterdemand;

import feign.FeignException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@FeignClient(name="ms2-agro-environment")
interface ForecastClient {
    record Weather(String provider, Boolean stale, Boolean demoData, List<Day> days) {}
    record Day(LocalDate date, Double et0Mm) {}

    @GetMapping("/internal/weather/daily")
    Weather daily(@RequestParam("lat") BigDecimal latitude, @RequestParam("lon") BigDecimal longitude,
                  @RequestParam("from") String from, @RequestParam("to") String to,
                  @RequestHeader("Authorization") String token);
}

/** Gets the reference evapotranspiration (ET0) of one day from MS2. A missing value is never replaced by zero. */
@Component
class ForecastEt0 {
    record Value(double et0Mm, String provider, boolean stale, boolean demoData) {}

    private final ForecastClient forecasts;

    ForecastEt0(ForecastClient forecasts) { this.forecasts = forecasts; }

    Value find(BigDecimal latitude, BigDecimal longitude, LocalDate date, String token) {
        if (latitude == null || longitude == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This plot has no coordinates. Enter ET0 yourself.");
        ForecastClient.Weather weather;
        try { weather = forecasts.daily(latitude, longitude, date.toString(), date.toString(), token); }
        catch (FeignException e) {
            if (e.status() == 400)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "MS2 has no forecast for this date. Enter ET0 yourself.");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The MS2 forecast is unavailable. Enter ET0 yourself.");
        }
        Double et0 = weather == null || weather.days() == null ? null : weather.days().stream()
                .filter(day -> date.equals(day.date())).map(ForecastClient.Day::et0Mm)
                .filter(java.util.Objects::nonNull).findFirst().orElse(null);
        if (et0 == null)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "MS2 has no ET0 value for this date. Enter it yourself.");
        return new Value(et0, weather.provider(), Boolean.TRUE.equals(weather.stale()), Boolean.TRUE.equals(weather.demoData()));
    }
}
