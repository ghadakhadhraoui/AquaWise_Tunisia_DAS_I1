package tn.aquawise.environment;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Daily weather for other microservices: real Open-Meteo forecasts, or labelled demonstration data. */
@Service
public class DailyWeatherService {
    static final int MAX_DEMO_DAYS = 31;
    static final int FORECAST_DAYS = 16;
    private static final Duration SNAPSHOT_LIFETIME = Duration.ofHours(24);
    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
    private static final Instant DEMO_FETCHED_AT = Instant.parse("2026-11-30T09:00:00Z");

    // One row per weekday, Monday to Sunday: ET0 (mm), rain (mm), temperature (°C).
    private static final String[][] DEMO_WEEK = {
            {"4.2", "0.0", "28.0"},
            {"4.5", "0.0", "29.5"},
            {"4.8", "0.0", "31.0"},
            {"3.6", "2.5", "26.0"},
            {"3.1", "6.0", "23.5"},
            {"3.9", "0.0", "26.5"},
            {"4.1", "0.0", "27.5"}
    };

    private final OpenMeteoClient provider;
    private final boolean demo;
    private final Clock clock;
    // Last good answers, used for up to 24 hours when Open-Meteo is down. Lost when MS2 restarts.
    private final Map<String, DailyWeather> snapshots = new ConcurrentHashMap<>();

    @Autowired
    public DailyWeatherService(OpenMeteoClient provider, @Value("${ms2.weather.demo:false}") boolean demo) {
        this(provider, demo, Clock.systemUTC());
    }

    DailyWeatherService(OpenMeteoClient provider, boolean demo, Clock clock) {
        this.provider = provider;
        this.demo = demo;
        this.clock = clock;
    }

    /** Both dates are included. The coordinates are sent back unchanged because MS4 checks them. */
    public DailyWeather find(BigDecimal latitude, BigDecimal longitude, LocalDate from, LocalDate to) {
        requireBetween(latitude, 90, "Latitude");
        requireBetween(longitude, 180, "Longitude");
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("'from' must not be after 'to'");
        }
        return demo ? demoWeather(latitude, longitude, from, to) : realWeather(latitude, longitude, from, to);
    }

    /** The next days, starting today in Tunisia. */
    public DailyWeather nextDays(BigDecimal latitude, BigDecimal longitude, int count) {
        LocalDate today = LocalDate.now(clock.withZone(TUNIS));
        return find(latitude, longitude, today, today.plusDays(count - 1L));
    }

    private DailyWeather realWeather(BigDecimal latitude, BigDecimal longitude, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock.withZone(TUNIS));
        LocalDate lastDay = today.plusDays(FORECAST_DAYS - 1);
        if (from.isBefore(today) || to.isAfter(lastDay)) {
            throw new IllegalArgumentException("Real forecasts are available from " + today + " to " + lastDay);
        }
        Instant now = clock.instant();
        snapshots.values().removeIf(saved -> isExpired(saved, now));
        String key = latitude.toPlainString() + "|" + longitude.toPlainString() + "|" + from + "|" + to;
        try {
            var weather = new DailyWeather(latitude, longitude, "Open-Meteo", now, false, false,
                    provider.forecast(latitude, longitude, from, to));
            snapshots.put(key, weather);
            return weather;
        } catch (WeatherUnavailableException error) {
            DailyWeather saved = snapshots.get(key);
            if (saved == null) {
                throw error;
            }
            return new DailyWeather(saved.latitude(), saved.longitude(), saved.provider(), saved.fetchedAt(),
                    true, false, saved.days());
        }
    }

    private static boolean isExpired(DailyWeather saved, Instant now) {
        return Duration.between(saved.fetchedAt(), now).compareTo(SNAPSHOT_LIFETIME) >= 0;
    }

    private static DailyWeather demoWeather(BigDecimal latitude, BigDecimal longitude, LocalDate from, LocalDate to) {
        if (ChronoUnit.DAYS.between(from, to) >= MAX_DEMO_DAYS) {
            throw new IllegalArgumentException("Ask for at most " + MAX_DEMO_DAYS + " days");
        }
        List<DailyWeather.Day> days = from.datesUntil(to.plusDays(1)).map(DailyWeatherService::demoDay).toList();
        return new DailyWeather(latitude, longitude, "DEMO_DAILY_WEATHER_FIXTURE", DEMO_FETCHED_AT, false, true, days);
    }

    private static DailyWeather.Day demoDay(LocalDate date) {
        String[] values = DEMO_WEEK[date.getDayOfWeek().getValue() - 1];
        return new DailyWeather.Day(date, new BigDecimal(values[0]), new BigDecimal(values[1]),
                new BigDecimal(values[2]), "FORECAST");
    }

    private static void requireBetween(BigDecimal value, int limit, String name) {
        if (value.abs().compareTo(BigDecimal.valueOf(limit)) > 0) {
            throw new IllegalArgumentException(name + " must be between -" + limit + " and " + limit);
        }
    }
}
