package tn.aquawise.environment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record WeatherSnapshot(UUID plotId, Instant fetchedAt, BigDecimal et0Mm, String provider,
                              BigDecimal temperatureC, BigDecimal dailyMaximumTemperatureC,
                              BigDecimal dailyRainMm, BigDecimal windSpeedKmh, BigDecimal humidityPercent,
                              java.time.LocalDate weatherDate) {
    // Preserve existing callers; unavailable weather fields remain unknown, never zero.
    public WeatherSnapshot(UUID plotId, Instant fetchedAt, BigDecimal et0Mm, String provider) {
        this(plotId, fetchedAt, et0Mm, provider, null, null, null, null, null, null);
    }
}
