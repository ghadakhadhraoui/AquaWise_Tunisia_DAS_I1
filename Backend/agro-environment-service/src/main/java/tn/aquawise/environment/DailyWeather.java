package tn.aquawise.environment;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Answer of GET /internal/weather/daily, in the format MS4 expects. */
public record DailyWeather(BigDecimal latitude, BigDecimal longitude, String provider, Instant fetchedAt,
                           boolean stale, boolean demoData, List<Day> days) {

    public record Day(LocalDate date, BigDecimal et0Mm, BigDecimal rainMm, BigDecimal temperatureC,
                      String dataKind) { }
}
