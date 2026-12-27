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
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Daily weather for other microservices: real Open-Meteo forecasts, or labelled demonstration data. */
@Service
public class DailyWeatherService {
    static final int MAX_DEMO_DAYS = 31;
    static final int FORECAST_DAYS = 16;
    static final int PAST_DAYS = 90;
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
    private final SavedWeather saved;

    @Autowired
    public DailyWeatherService(OpenMeteoClient provider, @Value("${ms2.weather.demo:false}") boolean demo,
                               WeatherSnapshotStore saved) {
        this(provider, demo, Clock.systemUTC(), saved);
    }

    /** Without a database: the last good answers stay in memory. */
    DailyWeatherService(OpenMeteoClient provider, boolean demo, Clock clock) {
        this(provider, demo, clock, new InMemoryWeather());
    }

    private DailyWeatherService(OpenMeteoClient provider, boolean demo, Clock clock, SavedWeather saved) {
        this.provider = provider;
        this.demo = demo;
        this.clock = clock;
        this.saved = saved;
    }

    /** Last good answers, used for less than 24 hours when Open-Meteo is down. */
    interface SavedWeather {
        void save(DailyWeather weather);

        /** Empty when a day is missing or was fetched at or before the limit. */
        Optional<DailyWeather> find(BigDecimal latitude, BigDecimal longitude, LocalDate from, LocalDate to, Instant limit);
    }

    private static final class InMemoryWeather implements SavedWeather {
        private final Map<String, DailyWeather> answers = new ConcurrentHashMap<>();

        @Override public void save(DailyWeather weather) {
            answers.put(key(weather.latitude(), weather.longitude(), weather.days().get(0).date(),
                    weather.days().get(weather.days().size() - 1).date()), weather);
        }

        @Override public Optional<DailyWeather> find(BigDecimal latitude, BigDecimal longitude, LocalDate from,
                                                     LocalDate to, Instant limit) {
            return Optional.ofNullable(answers.get(key(latitude, longitude, from, to)))
                    .filter(weather -> weather.fetchedAt().isAfter(limit));
        }

        private static String key(BigDecimal latitude, BigDecimal longitude, LocalDate from, LocalDate to) {
            return latitude.toPlainString() + "|" + longitude.toPlainString() + "|" + from + "|" + to;
        }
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
        if (to.isBefore(today)) return pastWeather(latitude, longitude, from, to, today);
        if (from.isBefore(today) || to.isAfter(lastDay)) {
            throw new IllegalArgumentException("Real forecasts are available from " + today + " to " + lastDay);
        }
        Instant now = clock.instant();
        try {
            var weather = new DailyWeather(latitude, longitude, "Open-Meteo", now, false, false,
                    provider.forecast(latitude, longitude, from, to));
            saved.save(weather);
            return weather;
        } catch (WeatherUnavailableException error) {
            return saved.find(latitude, longitude, from, to, now.minus(SNAPSHOT_LIFETIME))
                    .map(copy -> new DailyWeather(latitude, longitude, copy.provider(), copy.fetchedAt(), true, false, copy.days()))
                    .orElseThrow(() -> error);
        }
    }

    /** Days that are over, for the MS6 comparison. Never mixed with a forecast. */
    private DailyWeather pastWeather(BigDecimal latitude, BigDecimal longitude, LocalDate from, LocalDate to, LocalDate today) {
        if (from.isBefore(today.minusDays(PAST_DAYS))) {
            throw new IllegalArgumentException("Past weather is available from " + today.minusDays(PAST_DAYS));
        }
        return new DailyWeather(latitude, longitude, "Open-Meteo", clock.instant(), false, false,
                provider.pastDays(latitude, longitude, from, to));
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
