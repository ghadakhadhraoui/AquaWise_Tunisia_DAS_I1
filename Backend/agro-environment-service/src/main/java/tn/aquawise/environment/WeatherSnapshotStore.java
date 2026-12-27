package tn.aquawise.environment;

import jakarta.persistence.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** One forecast day of one place. Public grid data, so it has no owner. */
@Entity
@Table(name = "weather_snapshot", uniqueConstraints = @UniqueConstraint(columnNames = {"latitude", "longitude", "date"}))
class WeatherSnapshotDay {
    @Id @GeneratedValue(strategy = GenerationType.UUID) UUID id;
    @Column(nullable = false, precision = 5, scale = 2) BigDecimal latitude;
    @Column(nullable = false, precision = 5, scale = 2) BigDecimal longitude;
    @Column(name = "date", nullable = false) LocalDate date;
    @Column(precision = 8, scale = 3) BigDecimal et0Mm;
    @Column(precision = 8, scale = 3) BigDecimal rainMm;
    @Column(precision = 6, scale = 2) BigDecimal temperatureC;
    @Column(nullable = false) String dataKind;
    @Column(nullable = false) String provider;
    @Column(nullable = false) Instant fetchedAt;
}

interface WeatherSnapshotRepository extends JpaRepository<WeatherSnapshotDay, UUID> {
    List<WeatherSnapshotDay> findByLatitudeAndLongitudeAndDateBetweenOrderByDate(
            BigDecimal latitude, BigDecimal longitude, LocalDate from, LocalDate to);
}

/** Keeps the last good forecast in environment_db, so it survives a restart of MS2. */
@Component
public class WeatherSnapshotStore implements DailyWeatherService.SavedWeather {
    private static final Logger LOG = LoggerFactory.getLogger(WeatherSnapshotStore.class);
    private final WeatherSnapshotRepository rows;
    private final TransactionTemplate transaction;

    WeatherSnapshotStore(WeatherSnapshotRepository rows, PlatformTransactionManager transactions) {
        this.rows = rows;
        this.transaction = new TransactionTemplate(transactions);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public void save(DailyWeather weather) {
        try {
            transaction.executeWithoutResult(status -> write(weather));
        } catch (RuntimeException error) {
            // A copy that cannot be saved (for example two requests at once) must not hide a good answer.
            LOG.warn("Forecast copy not saved: {}", error.getMessage());
        }
    }

    private void write(DailyWeather weather) {
        var days = weather.days();
        BigDecimal latitude = rounded(weather.latitude());
        BigDecimal longitude = rounded(weather.longitude());
        Map<LocalDate, WeatherSnapshotDay> known = rows.findByLatitudeAndLongitudeAndDateBetweenOrderByDate(latitude,
                longitude, days.get(0).date(), days.get(days.size() - 1).date())
                .stream().collect(Collectors.toMap(row -> row.date, Function.identity()));
        for (var day : days) {
            var row = known.getOrDefault(day.date(), new WeatherSnapshotDay());
            row.latitude = latitude;
            row.longitude = longitude;
            row.date = day.date();
            row.et0Mm = day.et0Mm();
            row.rainMm = day.rainMm();
            row.temperatureC = day.temperatureC();
            row.dataKind = day.dataKind();
            row.provider = weather.provider();
            row.fetchedAt = weather.fetchedAt();
            rows.save(row);
        }
    }

    @Override
    public Optional<DailyWeather> find(BigDecimal latitude, BigDecimal longitude, LocalDate from, LocalDate to, Instant limit) {
        var saved = rows.findByLatitudeAndLongitudeAndDateBetweenOrderByDate(rounded(latitude), rounded(longitude), from, to);
        boolean complete = saved.size() == from.datesUntil(to.plusDays(1)).count();
        if (!complete || saved.stream().anyMatch(row -> !row.fetchedAt.isAfter(limit))) return Optional.empty();
        // The oldest day decides how old the whole answer is.
        var oldest = saved.stream().min(java.util.Comparator.comparing(row -> row.fetchedAt)).orElseThrow();
        return Optional.of(new DailyWeather(latitude, longitude, oldest.provider, oldest.fetchedAt, true, false,
                saved.stream().map(row -> new DailyWeather.Day(row.date, row.et0Mm, row.rainMm, row.temperatureC, row.dataKind)).toList()));
    }

    /** About one kilometre: near plots share a copy. */
    static BigDecimal rounded(BigDecimal coordinate) { return coordinate.setScale(2, RoundingMode.HALF_UP); }
}
