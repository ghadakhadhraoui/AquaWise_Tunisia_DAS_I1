package tn.aquawise.waterdemand;

import feign.FeignException;
import io.swagger.v3.oas.annotations.Hidden;
import java.math.*;
import java.time.*;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@FeignClient(name = "ms3-crop-suitability", contextId = "season-crop")
interface SeasonCropClient {
    record Season(UUID plantingId, UUID plotId, UUID farmId, String cropCode, String status, LocalDate firstDay, LocalDate lastDay) {}
    record DailyKc(List<Day> days) {}
    record Day(LocalDate date, BigDecimal kc) {}
    @GetMapping("/internal/plantings/{id}")
    Season season(@PathVariable("id") UUID id, @RequestHeader("Authorization") String token);
    @GetMapping("/internal/plantings/{id}/kc")
    DailyKc kc(@PathVariable("id") UUID id, @RequestParam("from") String from, @RequestParam("to") String to,
               @RequestHeader("Authorization") String token);
}

@FeignClient(name = "ms1-farm-plot", contextId = "season-farm")
interface SeasonFarmClient {
    record Plot(BigDecimal areaM2, BigDecimal efficiencyFraction, BigDecimal latitude, BigDecimal longitude) {}
    @GetMapping("/api/v1/plots/{id}")
    Plot plot(@PathVariable("id") UUID id, @RequestHeader("Authorization") String token);
}

@FeignClient(name = "ms2-agro-environment", contextId = "season-climate")
interface SeasonClimateClient {
    record Climate(String provider, int fromYear, int toYear, boolean demoData, List<Month> months) {}
    record Month(int month, BigDecimal et0LowMm, BigDecimal et0TypicalMm, BigDecimal et0HighMm) {}
    @GetMapping("/api/v1/climate/historical")
    Climate climate(@RequestParam("lat") BigDecimal latitude, @RequestParam("lon") BigDecimal longitude,
                    @RequestHeader("Authorization") String token);
}

/** Crop water for whole months, built from past years. A scenario, not a prediction. */
@Service
class SeasonEstimates {
    enum Scenario { LOW, TYPICAL, HIGH }
    record Request(UUID plantingId, Scenario scenario, YearMonth fromMonth, Integer months) {}
    /** seasonDays: the days of the month when the crop is in the field. The month's ET0 is counted for those days only. */
    record Month(String month, int seasonDays, BigDecimal et0Mm, BigDecimal meanKc, BigDecimal etcMm, BigDecimal cropUseM3, BigDecimal grossM3) {}
    record Estimate(UUID plantingId, UUID plotId, UUID farmId, String cropCode, Scenario scenario, String resultKind,
                    String methodVersion, String climateSource, boolean demoData, List<Month> months, String note) {}

    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private final SeasonCropClient crops;
    private final SeasonFarmClient farms;
    private final SeasonClimateClient climates;

    SeasonEstimates(SeasonCropClient crops, SeasonFarmClient farms, SeasonClimateClient climates) {
        this.crops = crops; this.farms = farms; this.climates = climates;
    }

    Estimate estimate(Request request, String token) {
        if (request.plantingId() == null || request.scenario() == null || request.fromMonth() == null
                || request.months() == null || request.months() < 1 || request.months() > 12)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Give plantingId, scenario, fromMonth (2027-07) and 1 to 12 months");
        var season = call("MS3", () -> crops.season(request.plantingId(), token));
        LocalDate from = later(request.fromMonth().atDay(1), season.firstDay());
        LocalDate to = earlier(request.fromMonth().plusMonths(request.months() - 1L).atEndOfMonth(), season.lastDay());
        if (from.isAfter(to))
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "The crop is not in the field in these months: "
                + season.firstDay() + " to " + season.lastDay());
        var kc = call("MS3", () -> crops.kc(request.plantingId(), from.toString(), to.toString(), token)).days();
        var plot = call("MS1", () -> farms.plot(season.plotId(), token));
        if (plot.latitude() == null || plot.longitude() == null)
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "This plot has no coordinates");
        var climate = call("MS2", () -> climates.climate(plot.latitude(), plot.longitude(), token));
        Map<Integer, SeasonClimateClient.Month> past = new HashMap<>();
        climate.months().forEach(month -> past.put(month.month(), month));
        Map<YearMonth, List<BigDecimal>> daily = new TreeMap<>();
        kc.forEach(day -> daily.computeIfAbsent(YearMonth.from(day.date()), month -> new ArrayList<>()).add(day.kc()));
        List<Month> months = new ArrayList<>();
        daily.forEach((month, values) -> months.add(month(month, values, past.get(month.getMonthValue()), request.scenario(), plot)));
        return new Estimate(request.plantingId(), season.plotId(), season.farmId(), season.cropCode(), request.scenario(), "SCENARIO",
            "fao56-single-kc-v1", climate.provider() + " " + climate.fromYear() + "-" + climate.toYear(), climate.demoData(), months,
            "Built from past years. Not a prediction. Rain is not subtracted.");
    }

    static Month month(YearMonth month, List<BigDecimal> kc, SeasonClimateClient.Month past, Scenario scenario, SeasonFarmClient.Plot plot) {
        BigDecimal total = past == null ? null : switch (scenario) {
            case LOW -> past.et0LowMm();
            case TYPICAL -> past.et0TypicalMm();
            case HIGH -> past.et0HighMm();
        };
        if (total == null) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "ET0_MISSING: no past ET0 for " + month);
        BigDecimal days = BigDecimal.valueOf(kc.size());
        BigDecimal et0 = total.multiply(days).divide(BigDecimal.valueOf(month.lengthOfMonth()), PRECISION);
        BigDecimal meanKc = kc.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(days, PRECISION);
        BigDecimal etc = et0.multiply(meanKc, PRECISION);
        BigDecimal cropUse = etc.multiply(plot.areaM2()).divide(BigDecimal.valueOf(1000), PRECISION);
        BigDecimal gross = plot.efficiencyFraction() == null ? null : cropUse.divide(plot.efficiencyFraction(), PRECISION);
        return new Month(month.toString(), kc.size(), et0, meanKc, etc, cropUse, gross);
    }

    private static <T> T call(String service, Supplier<T> request) {
        try { return request.get(); }
        catch (FeignException error) {
            throw new ResponseStatusException(switch (error.status()) {
                case 401 -> HttpStatus.UNAUTHORIZED;
                case 403 -> HttpStatus.FORBIDDEN;
                case 404 -> HttpStatus.NOT_FOUND;
                case 422 -> HttpStatus.UNPROCESSABLE_CONTENT;
                default -> HttpStatus.SERVICE_UNAVAILABLE;
            }, service + " did not give the data for this scenario");
        }
    }
    private static LocalDate later(LocalDate a, LocalDate b) { return a.isAfter(b) ? a : b; }
    private static LocalDate earlier(LocalDate a, LocalDate b) { return a.isBefore(b) ? a : b; }
}

/** For MS5 only: the Gateway has no route to /internal. */
@Hidden
@RestController
class SeasonController {
    private final SeasonEstimates seasons;
    SeasonController(SeasonEstimates seasons) { this.seasons = seasons; }
    @PostMapping("/internal/water-estimates/season")
    SeasonEstimates.Estimate season(@RequestBody SeasonEstimates.Request request, @RequestHeader("Authorization") String token) {
        return seasons.estimate(request, token);
    }
}
