package tn.aquawise.waterdemand.weekly;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Provider contract for MS3, MS1 and MS2. Transport adapters must enforce owner access. */
public interface WeeklyPlanProvider {
    Planting planting(UUID plantingId, LocalDate from, LocalDate to, String ownerSub);

    void verifyPlot(UUID plotId, String ownerSub);

    Plot plot(UUID plotId, UUID farmId, String ownerSub);

    Weather weather(Location location, LocalDate from, LocalDate to, String ownerSub);

    record Planting(UUID plotId, UUID farmId, String cropCode, int cropProfileVersion,
                    Map<LocalDate, BigDecimal> dailyKc, boolean demoData) {}

    record Location(BigDecimal latitude, BigDecimal longitude) {}

    record Plot(BigDecimal areaM2, BigDecimal efficiencyFraction, Location location, boolean demoData) {}

    record Weather(String provider, Instant fetchedAt, Boolean stale, Map<LocalDate, WeatherDay> days,
                   boolean demoData) {}

    record WeatherDay(BigDecimal et0Mm, BigDecimal rainMm) {}

    enum FailureKind { UNAUTHORIZED, FORBIDDEN, NOT_FOUND, INVALID_DATA, UNAVAILABLE }

    final class Failure extends RuntimeException {
        private final FailureKind kind;
        private final List<String> missing;

        public Failure(FailureKind kind) {
            this(kind, List.of());
        }

        public Failure(FailureKind kind, List<String> missing) {
            super(kind.name());
            this.kind = kind;
            this.missing = List.copyOf(missing);
        }

        public FailureKind kind() {
            return kind;
        }

        public List<String> missing() {
            return missing;
        }
    }
}
