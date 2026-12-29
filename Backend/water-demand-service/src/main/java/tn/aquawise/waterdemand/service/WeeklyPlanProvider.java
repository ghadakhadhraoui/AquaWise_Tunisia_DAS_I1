package tn.aquawise.waterdemand.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/**
 * The data a weekly plan needs from MS3 (crop), MS1 (plot) and MS2 (weather).
 * The real implementation is client/FeignWeeklyPlanProvider; tests replace it with a mock.
 * An implementation throws ProviderException when a provider refuses or fails.
 */
public interface WeeklyPlanProvider {
    Planting planting(UUID plantingId, LocalDate from, LocalDate to, String ownerSub);

    Plot plot(UUID plotId, UUID farmId, String ownerSub);

    Weather weather(Location location, LocalDate from, LocalDate to, String ownerSub);

    record Planting(UUID plotId, UUID farmId, String cropCode, int cropProfileVersion,
                    Map<LocalDate, BigDecimal> dailyKc, boolean demoData) {}

    record Location(BigDecimal latitude, BigDecimal longitude) {}

    record Plot(BigDecimal areaM2, BigDecimal efficiencyFraction, Location location, boolean demoData) {}

    record Weather(String provider, Instant fetchedAt, Boolean stale, Map<LocalDate, WeatherDay> days,
                   boolean demoData) {}

    record WeatherDay(BigDecimal et0Mm, BigDecimal rainMm) {}
}
