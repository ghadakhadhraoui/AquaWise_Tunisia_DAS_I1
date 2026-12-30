package tn.aquawise.environment;

import jakarta.persistence.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/** What one calendar month was like in past years at one place. Public grid data, so it has no owner. */
@Entity
@Table(name = "climate_historical_summary",
        uniqueConstraints = @UniqueConstraint(columnNames = {"latitude", "longitude", "month_number"}))
class ClimateMonth {
    @Id @GeneratedValue(strategy = GenerationType.UUID) UUID id;
    @Column(nullable = false, precision = 5, scale = 2) BigDecimal latitude;
    @Column(nullable = false, precision = 5, scale = 2) BigDecimal longitude;
    @Column(name = "month_number", nullable = false) int month;
    @Column(precision = 9, scale = 3) BigDecimal et0LowMm;
    @Column(precision = 9, scale = 3) BigDecimal et0TypicalMm;
    @Column(precision = 9, scale = 3) BigDecimal et0HighMm;
    @Column(precision = 9, scale = 3) BigDecimal rainLowMm;
    @Column(precision = 9, scale = 3) BigDecimal rainTypicalMm;
    @Column(precision = 9, scale = 3) BigDecimal rainHighMm;
    @Column(precision = 6, scale = 2) BigDecimal temperatureTypicalC;
    int fromYear;
    int toYear;
    String provider;
    Instant computedAt;
}

interface ClimateMonthRepository extends JpaRepository<ClimateMonth, UUID> {
    List<ClimateMonth> findByLatitudeAndLongitudeOrderByMonth(BigDecimal latitude, BigDecimal longitude);
}

/** Low, typical and high months of the last ten full years. These are scenarios, not a prediction. */
@Service
public class ClimateService {
    private static final Logger LOG = LoggerFactory.getLogger(ClimateService.class);
    private static final int YEARS = 10;
    /** The archive publishes the last days of a year a few days late, and corrects them. */
    private static final int ARCHIVE_DELAY_DAYS = 5;
    private final ClimateMonthRepository rows;
    private final ClimateHistory archive;
    private final TransactionTemplate transaction;
    private final boolean demo;
    private volatile Instant nextTry = Instant.EPOCH;

    ClimateService(ClimateMonthRepository rows, ClimateHistory archive, PlatformTransactionManager transactions,
                   @Value("${ms2.weather.demo:false}") boolean demo) {
        this.rows = rows;
        this.archive = archive;
        this.demo = demo;
        this.transaction = new TransactionTemplate(transactions);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public record Month(int month, BigDecimal et0LowMm, BigDecimal et0TypicalMm, BigDecimal et0HighMm,
                        BigDecimal rainLowMm, BigDecimal rainTypicalMm, BigDecimal rainHighMm,
                        BigDecimal temperatureTypicalC) { }
    public record Climate(BigDecimal latitude, BigDecimal longitude, String provider, int fromYear, int toYear,
                          Instant computedAt, String dataKind, boolean demoData, List<Month> months, String note) { }

    /** Months from 1 to 12, both included. When 'from' is after 'to', the period crosses the new year. */
    public Climate historical(BigDecimal latitude, BigDecimal longitude, int from, int to) {
        if (latitude.abs().compareTo(BigDecimal.valueOf(90)) > 0 || longitude.abs().compareTo(BigDecimal.valueOf(180)) > 0)
            throw new IllegalArgumentException("Latitude or longitude is out of range");
        if (from < 1 || from > 12 || to < 1 || to > 12) throw new IllegalArgumentException("Months go from 1 to 12");
        List<ClimateMonth> year = demo ? demoYear() : year(latitude, longitude);
        var first = year.get(0);
        List<Month> months = year.stream()
                .filter(row -> from <= to ? row.month >= from && row.month <= to : row.month >= from || row.month <= to)
                .map(row -> new Month(row.month, row.et0LowMm, row.et0TypicalMm, row.et0HighMm, row.rainLowMm,
                        row.rainTypicalMm, row.rainHighMm, row.temperatureTypicalC)).toList();
        return new Climate(latitude, longitude, first.provider, first.fromYear, first.toYear, first.computedAt,
                "SCENARIO", demo, months, "Built from past years on a grid of several kilometres. Not a prediction.");
    }

    private List<ClimateMonth> year(BigDecimal latitude, BigDecimal longitude) {
        BigDecimal lat = WeatherSnapshotStore.rounded(latitude), lon = WeatherSnapshotStore.rounded(longitude);
        int lastYear = lastFullYear(LocalDate.now(ZoneId.of("Africa/Tunis")));
        var saved = rows.findByLatitudeAndLongitudeOrderByMonth(lat, lon);
        if (saved.size() == 12 && saved.get(0).toYear >= lastYear) return saved;
        if (saved.size() == 12 && Instant.now().isBefore(nextTry)) return saved;
        List<ClimateMonth> fresh;
        try {
            var days = archive.years(lat, lon, lastYear - YEARS + 1, lastYear);
            requireFullYear(days, lastYear);
            fresh = summarize(days, lastYear);
        } catch (WeatherUnavailableException error) {
            if (saved.size() != 12) throw error;
            nextTry = Instant.now().plus(Duration.ofHours(1));
            return saved; // The older summary keeps its own years on the answer.
        }
        fresh.forEach(row -> { row.latitude = lat; row.longitude = lon; });
        try {
            transaction.executeWithoutResult(status -> {
                rows.deleteAllInBatch(saved);
                rows.saveAll(fresh);
            });
        } catch (RuntimeException error) {
            LOG.warn("Climate summary not saved: {}", error.getMessage());
        }
        return fresh;
    }

    /** On 3 January 2027 the last full year is still 2025: December 2026 is not final in the archive. */
    static int lastFullYear(LocalDate today) {
        return today.minusDays(ARCHIVE_DELAY_DAYS).getYear() - 1;
    }

    /** Ten years must be ten complete years: a missing December would be saved for a whole year without a word. */
    static void requireFullYear(ClimateHistory.Daily days, int year) {
        var complete = ClimateHistory.monthTotals(days.time(), days.et0Mm()).keySet().stream()
                .filter(month -> month.getYear() == year).count();
        if (complete != 12) throw new WeatherUnavailableException("The Open-Meteo archive is not complete for " + year, null);
    }

    static List<ClimateMonth> summarize(ClimateHistory.Daily days, int lastYear) {
        var et0 = ClimateHistory.monthTotals(days.time(), days.et0Mm());
        var rain = ClimateHistory.monthTotals(days.time(), days.rainMm());
        var temperature = ClimateHistory.monthTotals(days.time(), days.temperatureC());
        if (et0.isEmpty()) throw new WeatherUnavailableException("The Open-Meteo archive has no complete month", null);
        List<ClimateMonth> year = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            var row = new ClimateMonth();
            row.month = month;
            var water = ClimateHistory.range(ofMonth(et0, month));
            var wet = ClimateHistory.range(ofMonth(rain, month));
            if (water != null) { row.et0LowMm = water.low(); row.et0TypicalMm = water.typical(); row.et0HighMm = water.high(); }
            if (wet != null) { row.rainLowMm = wet.low(); row.rainTypicalMm = wet.typical(); row.rainHighMm = wet.high(); }
            var warm = ClimateHistory.range(meansOfMonth(temperature, month));
            if (warm != null) row.temperatureTypicalC = warm.typical().setScale(1, RoundingMode.HALF_UP);
            row.fromYear = et0.keySet().iterator().next().getYear();
            row.toYear = lastYear;
            row.provider = "Open-Meteo archive";
            row.computedAt = Instant.now();
            year.add(row);
        }
        return year;
    }

    private static List<BigDecimal> ofMonth(Map<YearMonth, BigDecimal> totals, int month) {
        return totals.entrySet().stream().filter(item -> item.getKey().getMonthValue() == month)
                .map(Map.Entry::getValue).collect(Collectors.toList());
    }

    private static List<BigDecimal> meansOfMonth(Map<YearMonth, BigDecimal> totals, int month) {
        return totals.entrySet().stream().filter(item -> item.getKey().getMonthValue() == month)
                .map(item -> item.getValue().divide(BigDecimal.valueOf(item.getKey().lengthOfMonth()), 3, RoundingMode.HALF_UP))
                .collect(Collectors.toList());
    }

    /** Invented months for a demonstration without internet, always marked demoData. */
    private static List<ClimateMonth> demoYear() {
        String[][] values = { // typical ET0 mm, rain mm, temperature C
                {"50", "30", "11"}, {"62", "28", "12"}, {"95", "35", "14"}, {"120", "28", "17"}, {"155", "18", "21"}, {"180", "8", "26"},
                {"205", "2", "29"}, {"190", "8", "29"}, {"135", "30", "25"}, {"95", "38", "21"}, {"62", "30", "16"}, {"48", "32", "12"}};
        List<ClimateMonth> year = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            var row = new ClimateMonth();
            BigDecimal et0 = new BigDecimal(values[month - 1][0]), rain = new BigDecimal(values[month - 1][1]);
            row.month = month;
            row.et0TypicalMm = et0; row.et0LowMm = et0.multiply(new BigDecimal("0.92")); row.et0HighMm = et0.multiply(new BigDecimal("1.08"));
            row.rainTypicalMm = rain; row.rainLowMm = rain.multiply(new BigDecimal("0.3")); row.rainHighMm = rain.multiply(new BigDecimal("2"));
            row.temperatureTypicalC = new BigDecimal(values[month - 1][2]);
            row.fromYear = 2016; row.toYear = 2025; row.provider = "DEMO_CLIMATE_FIXTURE"; row.computedAt = Instant.parse("2026-11-30T09:00:00Z");
            year.add(row);
        }
        return year;
    }
}
