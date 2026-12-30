package tn.aquawise.waterdemand.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import tn.aquawise.waterdemand.calculator.SeasonInputs;
import tn.aquawise.waterdemand.client.ms1.FarmPlotClient.PlotDetails;
import tn.aquawise.waterdemand.client.ms2.ClimateClient.Climate;
import tn.aquawise.waterdemand.client.ms3.CropSuitabilityClient.KcDay;
import tn.aquawise.waterdemand.client.ms3.CropSuitabilityClient.PlantingKc;
import tn.aquawise.waterdemand.client.ms3.CropSuitabilityClient.PlantingSeason;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;
import tn.aquawise.waterdemand.exception.SeasonDataException;

/**
 * Checks the answers of MS3, MS1 and MS2 before a seasonal calculation. No HTTP and no database here.
 * A missing or inconsistent value stops the calculation (422): MS4 never invents a value.
 */
final class SeasonInputChecks {
    private SeasonInputChecks() {}

    static void planting(PlantingSeason season, UUID requestedId) {
        if (season == null || season.plotId() == null || season.farmId() == null
                || season.firstDay() == null || season.lastDay() == null) {
            throw refused("PLANTING_DATA_MISSING", "MS3 did not give the plot, the farm and the season of this planting.",
                    List.of("planting"));
        }
        if (!requestedId.equals(season.plantingId())) {
            throw refused("PLANTING_INVALID_DATA", "MS3 answered for another planting.", List.of("plantingId"));
        }
    }

    /** Every day from 'from' to 'to' must have exactly one Kc. Returns the daily values by month. */
    static Map<YearMonth, List<BigDecimal>> dailyKc(PlantingKc reply, PlantingSeason season, LocalDate from, LocalDate to) {
        if (reply == null) {
            throw refused("KC_MISSING", "MS3 gave no Kc for this planting.", List.of("kc"));
        }
        if (!same(season.plantingId(), reply.plantingId()) || !same(season.plotId(), reply.plotId())
                || !same(season.farmId(), reply.farmId()) || !Objects.equals(season.cropCode(), reply.cropCode())) {
            throw refused("KC_INVALID_DATA", "The Kc of MS3 belongs to another planting, plot or crop.", List.of("planting"));
        }
        Map<LocalDate, BigDecimal> kcByDate = new HashMap<>();
        for (var day : reply.days() == null ? List.<KcDay>of() : reply.days()) {
            if (day == null || day.date() == null || day.date().isBefore(from) || day.date().isAfter(to)) {
                throw refused("KC_INVALID_DATA", "MS3 gave a Kc without a date or outside the requested period.",
                        List.of("kc " + (day == null ? null : day.date())));
            }
            if (kcByDate.containsKey(day.date())) {
                throw refused("KC_DUPLICATE_DATE", "MS3 gave two Kc values for the same day.", List.of("kc " + day.date()));
            }
            if (day.kc() != null && day.kc().signum() < 0) {
                throw refused("KC_INVALID_DATA", "Kc cannot be negative.", List.of("kc " + day.date()));
            }
            kcByDate.put(day.date(), day.kc());
        }
        List<String> missing = new ArrayList<>();
        Map<YearMonth, List<BigDecimal>> byMonth = new TreeMap<>();
        from.datesUntil(to.plusDays(1)).forEach(date -> {
            BigDecimal kc = kcByDate.get(date);
            if (kc == null) {
                missing.add("kc " + date);
            } else {
                byMonth.computeIfAbsent(YearMonth.from(date), month -> new ArrayList<>()).add(kc);
            }
        });
        if (!missing.isEmpty()) {
            throw refused("KC_MISSING", "No Kc for one or more days.", missing);
        }
        return byMonth;
    }

    /** An unknown efficiency (null) is accepted: the gross volume then stays unknown. */
    static void plot(PlotDetails plot, PlantingSeason season) {
        if (plot == null || plot.areaM2() == null) {
            throw refused("PLOT_DATA_MISSING", "MS1 did not give the area of this plot.", List.of("areaM2"));
        }
        if (!same(season.plotId(), plot.id()) || !same(season.farmId(), plot.farmId())) {
            throw refused("PLOT_INVALID_DATA", "MS1 and MS3 do not agree on the plot or the farm.", List.of("plot"));
        }
        if (plot.latitude() == null || plot.longitude() == null) {
            throw refused("PLOT_DATA_MISSING", "This plot has no coordinates", List.of("latitude", "longitude"));
        }
        if (plot.areaM2().signum() <= 0) {
            throw refused("PLOT_INVALID_DATA", "The plot area must be greater than zero.", List.of("areaM2"));
        }
        BigDecimal efficiency = plot.efficiencyFraction();
        if (efficiency != null && (efficiency.signum() <= 0 || efficiency.compareTo(BigDecimal.ONE) > 0)) {
            throw refused("PLOT_INVALID_DATA", "The irrigation efficiency must be above 0 and at most 1.",
                    List.of("efficiencyFraction"));
        }
        if (!(efficiency == null ? "UNKNOWN" : "DECLARED").equals(plot.efficiencyKind())) {
            throw refused("PLOT_INVALID_DATA", "The efficiency of MS1 does not match its label.", List.of("efficiencyKind"));
        }
    }

    /** Returns the past ET0 by calendar month (1 to 12). A month that MS2 does not know is simply absent. */
    static Map<Integer, SeasonInputs.PastEt0> climate(Climate climate) {
        if (climate == null || climate.months() == null || climate.demoData() == null
                || climate.provider() == null || climate.provider().isBlank()
                || climate.fromYear() == null || climate.toYear() == null) {
            throw refused("CLIMATE_DATA_MISSING", "MS2 did not give the climate with its source and years.", List.of("climate"));
        }
        if (climate.fromYear() > climate.toYear()) {
            throw refused("CLIMATE_INVALID_DATA", "The climate years of MS2 are not in order.", List.of("fromYear", "toYear"));
        }
        Map<Integer, SeasonInputs.PastEt0> byMonth = new HashMap<>();
        for (var month : climate.months()) {
            if (month == null || month.month() < 1 || month.month() > 12 || negative(month.et0LowMm())
                    || negative(month.et0TypicalMm()) || negative(month.et0HighMm())) {
                throw refused("CLIMATE_INVALID_DATA", "A climate month of MS2 is not valid.", List.of("climate"));
            }
            var past = new SeasonInputs.PastEt0(month.et0LowMm(), month.et0TypicalMm(), month.et0HighMm());
            if (byMonth.put(month.month(), past) != null) {
                throw refused("CLIMATE_INVALID_DATA", "MS2 gave the same month twice.", List.of("month " + month.month()));
            }
        }
        return byMonth;
    }

    /** A saved estimate needs more than a calculation: its sources, and the three scenarios of every month. */
    static void completeForHistory(SeasonInputs inputs) {
        if (!textFits(inputs.cropCode(), 100) || inputs.cropProfileVersion() == null || inputs.cropProfileVersion() < 1
                || !textFits(inputs.kcSource(), 255)) {
            throw refused("PLANTING_DATA_MISSING", "MS3 did not give the crop code, its version and the Kc source.",
                    List.of("cropCode", "profileVersion", "source"));
        }
        if (!textFits(inputs.climateProvider(), 255) || inputs.climateComputedAt() == null) {
            throw refused("CLIMATE_DATA_MISSING", "MS2 did not say when this climate was calculated.", List.of("computedAt"));
        }
        List<String> missing = new ArrayList<>();
        for (YearMonth month : inputs.dailyKc().keySet()) {
            for (SeasonScenario scenario : SeasonScenario.values()) {
                if (pastEt0(inputs, scenario, month) == null) {
                    missing.add("et0 " + scenario + " " + month);
                }
            }
        }
        if (!missing.isEmpty()) {
            throw refused("ET0_MISSING", "MS2 has no past ET0 for one or more scenarios.", missing);
        }
        for (YearMonth month : inputs.dailyKc().keySet()) {
            var past = inputs.pastEt0().get(month.getMonthValue());
            if (past.lowMm().compareTo(past.typicalMm()) > 0 || past.typicalMm().compareTo(past.highMm()) > 0) {
                throw refused("CLIMATE_INVALID_DATA", "The low, typical and high ET0 of MS2 are not in order.",
                        List.of("et0 " + month));
            }
        }
    }

    /** The past ET0 total of the month for one scenario, or null. */
    static BigDecimal pastEt0(SeasonInputs inputs, SeasonScenario scenario, YearMonth month) {
        var past = inputs.pastEt0().get(month.getMonthValue());
        return past == null ? null : past.of(scenario);
    }

    private static boolean same(UUID expected, String actual) {
        return expected.toString().equalsIgnoreCase(actual);
    }

    private static boolean negative(BigDecimal value) {
        return value != null && value.signum() < 0;
    }

    private static boolean textFits(String text, int limit) {
        return text != null && !text.isBlank() && text.length() <= limit;
    }

    private static SeasonDataException refused(String code, String message, List<String> fields) {
        return new SeasonDataException(HttpStatus.UNPROCESSABLE_CONTENT, code, message, fields);
    }
}
