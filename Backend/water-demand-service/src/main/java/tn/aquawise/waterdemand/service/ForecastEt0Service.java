package tn.aquawise.waterdemand.service;

import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.waterdemand.client.ms2.WeatherClient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/** Gets the reference evapotranspiration (ET0) of one day from MS2. A missing value is never replaced by zero. */
@Service
public class ForecastEt0Service {
    public record Et0(double et0Mm, String provider, boolean stale, boolean demoData) {}

    private final WeatherClient weather;

    public ForecastEt0Service(WeatherClient weather) {
        this.weather = weather;
    }

    public Et0 find(BigDecimal latitude, BigDecimal longitude, LocalDate date, String token) {
        if (latitude == null || longitude == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This plot has no coordinates. Enter ET0 yourself.");
        }
        WeatherClient.DailyWeather reply;
        try {
            reply = weather.getDailyWeather(latitude, longitude, date.toString(), date.toString(), token);
        } catch (FeignException e) {
            if (e.status() == 400) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "MS2 has no forecast for this date. Enter ET0 yourself.");
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The MS2 forecast is unavailable. Enter ET0 yourself.");
        }
        BigDecimal et0 = reply == null || reply.days() == null ? null : reply.days().stream()
                .filter(Objects::nonNull)
                .filter(day -> date.equals(day.date()))
                .map(WeatherClient.WeatherDay::et0Mm)
                .filter(Objects::nonNull)
                .findFirst().orElse(null);
        if (et0 == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "MS2 has no ET0 value for this date. Enter it yourself.");
        }
        return new Et0(et0.doubleValue(), reply.provider(), Boolean.TRUE.equals(reply.stale()),
                Boolean.TRUE.equals(reply.demoData()));
    }
}
