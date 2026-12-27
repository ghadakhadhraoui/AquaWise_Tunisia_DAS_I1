package tn.aquawise.cropsuitability;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;
import java.util.function.Supplier;

/** MS2 keeps the weather, the past climate and the soil. */
@FeignClient(name = "ms2-agro-environment")
interface CropEnvironmentClient {
    record Climate(String provider, int fromYear, int toYear, List<Month> months) { }
    record Month(int month, BigDecimal temperatureTypicalC) { }
    record Environment(Soil soilObservation) { }
    record Soil(BigDecimal pH, String source) { }

    @GetMapping("/api/v1/climate/historical")
    Climate climate(@RequestParam("lat") BigDecimal latitude, @RequestParam("lon") BigDecimal longitude);

    @GetMapping("/api/v1/environment/plots/{plotId}")
    Environment environment(@PathVariable("plotId") UUID plotId);
}

@Embeddable
@com.fasterxml.jackson.annotation.JsonAutoDetect(fieldVisibility = com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility.ANY)
class SuitabilityCheck {
    @Column(name = "check_name") String name;
    /** PASS, WARNING or UNKNOWN. */
    @Column(name = "check_result") String result;
    @Column(length = 500) String reason;
    String source;

    protected SuitabilityCheck() { }
    SuitabilityCheck(String name, String result, String reason, String source) {
        this.name = name; this.result = result; this.reason = reason; this.source = source;
    }
}

/** Planting window, season temperature and soil pH. Missing data gives UNKNOWN, never an assumed value. */
@Component
class SuitabilityChecks {
    private static final Logger LOG = LoggerFactory.getLogger(SuitabilityChecks.class);
    private final CropEnvironmentClient ms2;

    SuitabilityChecks(CropEnvironmentClient ms2) { this.ms2 = ms2; }

    List<SuitabilityCheck> run(CropProfile crop, LocalDate plantingDate, UUID plotId, BigDecimal latitude, BigDecimal longitude) {
        var climate = latitude == null || longitude == null || crop.tempOptMinC == null ? null
                : answer("climate", () -> ms2.climate(latitude, longitude));
        var environment = crop.phMin == null ? null : answer("soil", () -> ms2.environment(plotId));
        return List.of(window(crop, plantingDate), temperature(crop, plantingDate, climate),
                soil(crop, environment == null ? null : environment.soilObservation()));
    }

    private static <T> T answer(String what, Supplier<T> call) {
        try { return call.get(); }
        catch (RuntimeException error) {
            LOG.warn("MS2 gave no {}: {}", what, error.getMessage());
            return null;
        }
    }

    static SuitabilityCheck window(CropProfile crop, LocalDate plantingDate) {
        String name = "PLANTING_WINDOW";
        if (crop.plantingMonths == null) return new SuitabilityCheck(name, "UNKNOWN", "No planting months are recorded for this crop.", crop.source);
        List<Integer> months = Arrays.stream(crop.plantingMonths.split(",")).map(Integer::valueOf).toList();
        String list = String.join(", ", months.stream().map(SuitabilityChecks::monthName).toList());
        String month = monthName(plantingDate.getMonthValue());
        return months.contains(plantingDate.getMonthValue())
                ? new SuitabilityCheck(name, "PASS", month + " is inside the source months (" + list + ").", crop.sourceStages)
                : new SuitabilityCheck(name, "WARNING", month + " is outside the source months (" + list + ").", crop.sourceStages);
    }

    static SuitabilityCheck temperature(CropProfile crop, LocalDate plantingDate, CropEnvironmentClient.Climate climate) {
        String name = "SEASON_TEMPERATURE";
        if (crop.tempOptMinC == null || crop.tempOptMaxC == null || !CropSeason.hasSeason(crop))
            return new SuitabilityCheck(name, "UNKNOWN", "No source temperature range for this crop.", crop.sourceEcology);
        Map<Integer, BigDecimal> typical = new HashMap<>();
        if (climate != null && climate.months() != null)
            climate.months().forEach(month -> typical.put(month.month(), month.temperatureTypicalC()));
        Set<Integer> season = new LinkedHashSet<>();
        for (var month = YearMonth.from(plantingDate); !month.isAfter(YearMonth.from(CropSeason.lastDay(crop, plantingDate))); month = month.plusMonths(1))
            season.add(month.getMonthValue());
        if (season.stream().anyMatch(month -> typical.get(month) == null))
            return new SuitabilityCheck(name, "UNKNOWN", "Past climate from MS2 is not available now.", crop.sourceEcology);
        String source = crop.sourceEcology + "; typical months from MS2, " + climate.provider() + " " + climate.fromYear() + "-" + climate.toYear() + " (SCENARIO)";
        List<String> outside = new ArrayList<>(), extreme = new ArrayList<>();
        for (int month : season) {
            BigDecimal value = typical.get(month);
            if (value.compareTo(crop.tempOptMinC) < 0 || value.compareTo(crop.tempOptMaxC) > 0) outside.add(monthName(month) + " " + value.toPlainString() + " C");
            if (crop.tempAbsMinC != null && value.compareTo(crop.tempAbsMinC) < 0 || crop.tempAbsMaxC != null && value.compareTo(crop.tempAbsMaxC) > 0) extreme.add(monthName(month));
        }
        String best = crop.tempOptMinC.toPlainString() + "-" + crop.tempOptMaxC.toPlainString() + " C";
        if (outside.isEmpty()) return new SuitabilityCheck(name, "PASS", "Every season month is inside the best range " + best + ".", source);
        return new SuitabilityCheck(name, "WARNING", "Outside the best range " + best + ": " + String.join(", ", outside) + ". "
                + (extreme.isEmpty() ? "All months are inside the wide range." : "Also outside the wide range: " + String.join(", ", extreme) + "."), source);
    }

    static SuitabilityCheck soil(CropProfile crop, CropEnvironmentClient.Soil soil) {
        String name = "SOIL_PH";
        if (crop.phMin == null || crop.phMax == null) return new SuitabilityCheck(name, "UNKNOWN", "No source pH range for this crop.", crop.sourceEcology);
        if (soil == null || soil.pH() == null) return new SuitabilityCheck(name, "UNKNOWN", "MS2 has no soil pH for this plot. No value is assumed.", crop.sourceEcology);
        String range = crop.phMin.toPlainString() + "-" + crop.phMax.toPlainString();
        boolean inside = soil.pH().compareTo(crop.phMin) >= 0 && soil.pH().compareTo(crop.phMax) <= 0;
        return new SuitabilityCheck(name, inside ? "PASS" : "WARNING", "pH " + soil.pH().toPlainString() + (inside ? " is inside " : " is outside ")
                + range + ". Global table; not a local judgment.", crop.sourceEcology + "; " + soil.source());
    }

    /** One word for lists: a warning first, then unknown. It is not a score. */
    static String summary(List<SuitabilityCheck> checks) {
        if (checks.stream().anyMatch(check -> check.result.equals("WARNING"))) return "WARNING";
        return checks.stream().anyMatch(check -> check.result.equals("UNKNOWN")) ? "UNKNOWN" : "PASS";
    }

    private static String monthName(int month) { return java.time.Month.of(month).getDisplayName(TextStyle.FULL, Locale.ENGLISH); }
}
