package tn.aquawise.waterdemand.service;

import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.waterdemand.calculator.WaterDemandCalculator;
import tn.aquawise.waterdemand.client.ms1.FarmPlotClient;
import tn.aquawise.waterdemand.client.ms2.ClimateClient;
import tn.aquawise.waterdemand.client.ms3.CropSuitabilityClient;
import tn.aquawise.waterdemand.dto.request.SeasonEstimateRequest;
import tn.aquawise.waterdemand.dto.response.SeasonEstimateResponse;
import tn.aquawise.waterdemand.entity.WeekEstimate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

/** Crop water for whole months, built from past years (for MS5). A scenario, not a prediction. */
@Service
public class SeasonEstimateService {
    private final CropSuitabilityClient crops;
    private final FarmPlotClient farms;
    private final ClimateClient climates;
    private final WaterDemandCalculator calculator;

    public SeasonEstimateService(CropSuitabilityClient crops, FarmPlotClient farms, ClimateClient climates,
                                 WaterDemandCalculator calculator) {
        this.crops = crops;
        this.farms = farms;
        this.climates = climates;
        this.calculator = calculator;
    }

    public SeasonEstimateResponse estimate(SeasonEstimateRequest request, String token) {
        if (request.plantingId() == null || request.scenario() == null || request.fromMonth() == null
                || request.months() == null || request.months() < 1 || request.months() > 12) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Give plantingId, scenario, fromMonth (2027-07) and 1 to 12 months");
        }
        var season = call("MS3", () -> crops.getPlanting(request.plantingId(), token));
        LocalDate from = later(request.fromMonth().atDay(1), season.firstDay());
        LocalDate to = earlier(request.fromMonth().plusMonths(request.months() - 1L).atEndOfMonth(), season.lastDay());
        if (from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "The crop is not in the field in these months: "
                    + season.firstDay() + " to " + season.lastDay());
        }
        var kc = call("MS3", () -> crops.getDailyKc(request.plantingId(), from.toString(), to.toString(), token)).days();
        var plot = call("MS1", () -> farms.getPlot(season.plotId(), token));
        if (plot.latitude() == null || plot.longitude() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "This plot has no coordinates");
        }
        var climate = call("MS2", () -> climates.getHistoricalClimate(plot.latitude(), plot.longitude(), token));

        Map<Integer, ClimateClient.Month> pastMonths = new HashMap<>();
        climate.months().forEach(month -> pastMonths.put(month.month(), month));
        Map<YearMonth, List<BigDecimal>> kcByMonth = new TreeMap<>();
        kc.forEach(day -> kcByMonth.computeIfAbsent(YearMonth.from(day.date()), month -> new ArrayList<>()).add(day.kc()));

        List<SeasonEstimateResponse.Month> months = new ArrayList<>();
        kcByMonth.forEach((month, dailyKc) -> months.add(month(month, dailyKc,
                pastEt0(pastMonths.get(month.getMonthValue()), request, month), plot)));
        return new SeasonEstimateResponse(request.plantingId(), season.plotId(), season.farmId(), season.cropCode(),
                request.scenario(), "SCENARIO", WeekEstimate.METHOD_VERSION,
                climate.provider() + " " + climate.fromYear() + "-" + climate.toYear(), climate.demoData(), months,
                "Built from past years. Not a prediction. Rain is not subtracted.");
    }

    private SeasonEstimateResponse.Month month(YearMonth month, List<BigDecimal> dailyKc, BigDecimal pastEt0,
                                               FarmPlotClient.PlotDetails plot) {
        var demand = calculator.calculateMonth(pastEt0, month.lengthOfMonth(), dailyKc, plot.areaM2(),
                plot.efficiencyFraction());
        return new SeasonEstimateResponse.Month(month.toString(), dailyKc.size(), demand.et0Mm(), demand.meanKc(),
                demand.etcMm(), demand.cropUseM3(), demand.grossM3());
    }

    /** The past ET0 total of the month for the chosen scenario. A missing value stops the estimate. */
    private static BigDecimal pastEt0(ClimateClient.Month past, SeasonEstimateRequest request, YearMonth month) {
        BigDecimal total = past == null ? null : switch (request.scenario()) {
            case LOW -> past.et0LowMm();
            case TYPICAL -> past.et0TypicalMm();
            case HIGH -> past.et0HighMm();
        };
        if (total == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "ET0_MISSING: no past ET0 for " + month);
        }
        return total;
    }

    private static <T> T call(String service, Supplier<T> request) {
        try {
            return request.get();
        } catch (FeignException error) {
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
