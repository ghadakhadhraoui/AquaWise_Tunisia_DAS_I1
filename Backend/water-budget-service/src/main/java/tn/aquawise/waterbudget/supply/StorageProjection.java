package tn.aquawise.waterbudget.supply;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** How long the water of a basin lasts, day by day. It is true only if the reading, the deliveries and the plan are true. */
public record StorageProjection(String status, String resultKind, Reading reading, Cover confirmedOnly, Cover withExpected,
                                int assumedDays, int daysWithoutPlan, List<String> missing) {
    public record Reading(LocalDate date, BigDecimal volumeM3) {}
    /** firstUncoveredDate is null when the water lasts to the end of the plan. */
    public record Cover(LocalDate lastCoveredDate, LocalDate firstUncoveredDate, List<Day> days) {}
    /** stockM3 is the stock at the end of the day. The last day can be below zero: the plan needs more than the basin has. */
    public record Day(LocalDate date, BigDecimal inflowM3, BigDecimal useM3, String useKind, BigDecimal stockM3) {}

    /** One plot and one day of a plan. The caller keeps only the newest plan of each plot and day. */
    public record Planned(UUID plotId, LocalDate date, BigDecimal grossM3) {}
    /** A record of the farmer. Its volume can be unknown (null). */
    public record Recorded(UUID plotId, LocalDate date, BigDecimal volumeM3, java.time.Instant recordedAt) {
        public Recorded(UUID plotId, LocalDate date, BigDecimal volumeM3) { this(plotId,date,volumeM3,null); }
        // A reading already includes earlier withdrawals. Keep a zero marker to suppress the plan.
        public Recorded afterReading(LocalDate day, java.time.Instant at) {
            return day.equals(date) && (recordedAt == null || !recordedAt.isAfter(at))
                ? new Recorded(plotId,date,BigDecimal.ZERO,recordedAt) : this;
        }
    }
    public record Inflow(LocalDate date, BigDecimal volumeM3, boolean confirmed) {}

    public static final int MAX_READING_AGE_DAYS = 7;

    private record Key(UUID plot, LocalDate date) {}

    public static StorageProjection of(Reading reading, BigDecimal capacity, List<Planned> plans, List<Recorded> records,
                                       List<Inflow> inflows, LocalDate today) {
        if (reading == null) return unknown(null, "storageReading");
        if (ChronoUnit.DAYS.between(reading.date(), today) > MAX_READING_AGE_DAYS) return unknown(reading, "newStorageReading");
        Map<Key, BigDecimal> planned = new HashMap<>();
        LocalDate end = null;
        for (Planned plan : plans) {
            if (plan.date().isBefore(reading.date())) continue;
            planned.put(new Key(plan.plotId(), plan.date()), plan.grossM3());
            if (end == null || plan.date().isAfter(end)) end = plan.date();
        }
        if (end == null) return unknown(reading, "waterPlan");
        // Several records of one plot and day are added. One unknown volume makes the sum unknown.
        Map<Key, BigDecimal> recorded = new HashMap<>();
        for (Recorded record : records) {
            if (record.date().isBefore(reading.date()) || record.date().isAfter(end)) continue;
            Key key = new Key(record.plotId(), record.date());
            BigDecimal sum = recorded.getOrDefault(key, BigDecimal.ZERO);
            recorded.put(key, sum == null || record.volumeM3() == null ? null : sum.add(record.volumeM3()));
        }
        Map<LocalDate, BigDecimal> use = new HashMap<>();
        Map<LocalDate, Set<String>> kinds = new HashMap<>();
        Set<LocalDate> assumed = new HashSet<>();
        // A recorded volume replaces the plan of that plot and day. They are never added together.
        for (var entry : recorded.entrySet()) if (entry.getValue() != null) {
            use.merge(entry.getKey().date(), entry.getValue(), BigDecimal::add);
            kinds.computeIfAbsent(entry.getKey().date(), day -> new TreeSet<>()).add("RECORDED");
        }
        for (var entry : planned.entrySet()) {
            LocalDate date = entry.getKey().date();
            if (recorded.get(entry.getKey()) != null) continue;
            if (entry.getValue() == null) return unknown(reading, "efficiencyFraction");
            use.merge(date, entry.getValue(), BigDecimal::add);
            kinds.computeIfAbsent(date, day -> new TreeSet<>()).add("PLANNED");
            if (date.isBefore(today)) assumed.add(date);
        }
        int empty = 0;
        for (LocalDate date = reading.date(); !date.isAfter(end); date = date.plusDays(1)) if (!use.containsKey(date)) empty++;
        return new StorageProjection("PROJECTED", "ESTIMATED", reading,
            cover(reading, capacity, use, kinds, inflows, end, today, false), cover(reading, capacity, use, kinds, inflows, end, today, true),
            assumed.size(), empty, List.of());
    }

    private static Cover cover(Reading reading, BigDecimal capacity, Map<LocalDate, BigDecimal> use, Map<LocalDate, Set<String>> kinds,
                               List<Inflow> inflows, LocalDate end, LocalDate today, boolean expected) {
        BigDecimal stock = reading.volumeM3();
        LocalDate last = null;
        List<Day> days = new ArrayList<>();
        for (LocalDate day = reading.date(); !day.isAfter(end); day = day.plusDays(1)) {
            BigDecimal in = BigDecimal.ZERO;
            for (Inflow inflow : inflows) {
                // A turn that did not come on its day is not counted: nobody knows when it will come.
                boolean counts = inflow.confirmed() || expected && !inflow.date().isBefore(today);
                if (counts && inflow.volumeM3() != null && inflow.date().equals(day)) in = in.add(inflow.volumeM3());
            }
            stock = stock.add(in);
            if (capacity != null && stock.compareTo(capacity) > 0) stock = capacity;
            BigDecimal used = use.getOrDefault(day, BigDecimal.ZERO);
            stock = stock.subtract(used);
            days.add(new Day(day, in, used, String.join("+", kinds.getOrDefault(day, Set.of("NONE"))), stock));
            if (stock.signum() < 0) return new Cover(last, day, days);
            last = day;
        }
        return new Cover(last, null, days);
    }

    private static StorageProjection unknown(Reading reading, String missing) {
        return new StorageProjection("UNKNOWN", null, reading, null, null, 0, 0, List.of(missing));
    }
}
