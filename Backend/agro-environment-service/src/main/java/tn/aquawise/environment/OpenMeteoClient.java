package tn.aquawise.environment;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Calls the Open-Meteo forecast API (free for non-commercial use, no key). */
@Component
public class OpenMeteoClient {
    private final RestClient http;

    public OpenMeteoClient(@Value("${ms2.weather.open-meteo-url:https://api.open-meteo.com}") String baseUrl) {
        // MS4 waits 5 seconds for MS2, so MS2 must give up sooner than that.
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(1500);
        requestFactory.setReadTimeout(3000);
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory).build();
    }

    /** Returns one row per requested date. A value the provider does not give stays null. */
    public List<DailyWeather.Day> forecast(BigDecimal latitude, BigDecimal longitude, LocalDate from, LocalDate to) {
        Reply reply;
        try {
            reply = http.get().uri("/v1/forecast?latitude={lat}&longitude={lon}"
                            + "&daily=temperature_2m_max,precipitation_sum,et0_fao_evapotranspiration"
                            + "&timezone=Africa/Tunis&start_date={from}&end_date={to}",
                    latitude.toPlainString(), longitude.toPlainString(), from, to).retrieve().body(Reply.class);
        } catch (RestClientException error) {
            throw new WeatherUnavailableException("Open-Meteo did not answer correctly", error);
        }
        if (reply == null || reply.daily() == null || reply.daily().time() == null) {
            throw new WeatherUnavailableException("Open-Meteo returned no daily weather", null);
        }
        return toDays(reply.daily(), from, to);
    }

    /** Past days: the provider's model for days that are over, so they are ESTIMATED and not a forecast. */
    public List<DailyWeather.Day> pastDays(BigDecimal latitude, BigDecimal longitude, LocalDate from, LocalDate to) {
        return forecast(latitude, longitude, from, to).stream().map(day -> new DailyWeather.Day(day.date(), day.et0Mm(),
                day.rainMm(), day.temperatureC(), "ESTIMATED")).toList();
    }

    /** The weather now, with today's daily values. */
    public Now now(BigDecimal latitude, BigDecimal longitude) {
        Now reply;
        try {
            reply = http.get().uri("/v1/forecast?latitude={lat}&longitude={lon}"
                            + "&current=temperature_2m,relative_humidity_2m,wind_speed_10m"
                            + "&daily=temperature_2m_max,precipitation_sum,et0_fao_evapotranspiration"
                            + "&timezone=Africa/Tunis&forecast_days=1",
                    latitude.toPlainString(), longitude.toPlainString()).retrieve().body(Now.class);
        } catch (RestClientException error) {
            throw new WeatherUnavailableException("Open-Meteo did not answer correctly", error);
        }
        if (reply == null || reply.current() == null || reply.daily() == null || reply.daily().time() == null
                || reply.daily().time().isEmpty()) {
            throw new WeatherUnavailableException("Open-Meteo returned no current weather", null);
        }
        return reply;
    }

    static List<DailyWeather.Day> toDays(Daily daily, LocalDate from, LocalDate to) {
        List<DailyWeather.Day> days = new ArrayList<>();
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            int row = daily.time().indexOf(date);
            days.add(new DailyWeather.Day(date, value(daily.et0Mm(), row), value(daily.rainMm(), row),
                    value(daily.temperatureC(), row), "FORECAST"));
        }
        return days;
    }

    private static BigDecimal value(List<BigDecimal> column, int row) {
        return column == null || row < 0 || row >= column.size() ? null : column.get(row);
    }

    record Reply(Daily daily) { }

    record Now(Current current, Daily daily) { }

    record Current(@JsonProperty("temperature_2m") BigDecimal temperatureC,
                   @JsonProperty("relative_humidity_2m") BigDecimal humidityPercent,
                   @JsonProperty("wind_speed_10m") BigDecimal windSpeedKmh) { }

    record Daily(List<LocalDate> time,
                 @JsonProperty("temperature_2m_max") List<BigDecimal> temperatureC,
                 @JsonProperty("precipitation_sum") List<BigDecimal> rainMm,
                 @JsonProperty("et0_fao_evapotranspiration") List<BigDecimal> et0Mm) { }
}
