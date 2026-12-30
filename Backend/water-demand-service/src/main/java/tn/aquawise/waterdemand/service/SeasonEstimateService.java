package tn.aquawise.waterdemand.service;

import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tn.aquawise.waterdemand.calculator.SeasonInputs;
import tn.aquawise.waterdemand.calculator.SeasonMonth;
import tn.aquawise.waterdemand.calculator.WaterDemandCalculator;
import tn.aquawise.waterdemand.client.ms1.FarmPlotClient;
import tn.aquawise.waterdemand.client.ms2.ClimateClient;
import tn.aquawise.waterdemand.client.ms3.CropSuitabilityClient;
import tn.aquawise.waterdemand.dto.request.SeasonEstimateRequest;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;
import tn.aquawise.waterdemand.dto.response.SeasonEstimateResponse;
import tn.aquawise.waterdemand.entity.WeekEstimate;
import tn.aquawise.waterdemand.exception.SeasonDataException;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Crop water for whole months, built from past years. A scenario, not a prediction.
 * This class reads and calculates; it never saves. MS5 uses estimate(); SeasonalHistoryService uses the two other steps.
 */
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

    /** One scenario for MS5. Nothing is saved. */
    public SeasonEstimateResponse estimate(SeasonEstimateRequest request, String token) {
        if (request.scenario() == null) {
            throw invalidRequest("Give plantingId, scenario, fromMonth (2027-07) and 1 to 12 months");
        }
        var inputs = readInputs(request.plantingId(), request.fromMonth(), request.months(), token);
        var months = calculate(inputs, request.scenario()).stream()
                .map(month -> new SeasonEstimateResponse.Month(month.month().toString(), month.seasonDays(), month.et0Mm(),
                        month.meanKc(), month.etcMm(), month.cropUseM3(), month.grossM3())).toList();
        return new SeasonEstimateResponse(inputs.plantingId(), inputs.plotId(), inputs.farmId(), inputs.cropCode(),
                request.scenario(), "SCENARIO", WeekEstimate.METHOD_VERSION,
                inputs.climateProvider() + " " + inputs.climateFromYear() + "-" + inputs.climateToYear(),
                inputs.demoData(), months, "Built from past years. Not a prediction. Rain is not subtracted.");
    }

    /** Step 1: asks MS3 (season, Kc), MS1 (plot) and MS2 (past climate), and checks every answer. */
    SeasonInputs readInputs(UUID plantingId, YearMonth fromMonth, Integer months, String token) {
        if (plantingId == null || fromMonth == null || months == null || months < 1 || months > 12
                || fromMonth.getYear() < 1000 || fromMonth.getYear() > 9998) {
            throw invalidRequest("Give plantingId, fromMonth (2027-07) and 1 to 12 months");
        }
        var season = call("MS3", "CROP", () -> crops.getPlanting(plantingId, token));
        SeasonInputChecks.planting(season, plantingId);
        LocalDate from = later(fromMonth.atDay(1), season.firstDay());
        LocalDate to = earlier(fromMonth.plusMonths(months - 1L).atEndOfMonth(), season.lastDay());
        if (from.isAfter(to)) {
            throw new SeasonDataException(HttpStatus.UNPROCESSABLE_CONTENT, "OUTSIDE_SEASON",
                    "The crop is not in the field in these months: " + season.firstDay() + " to " + season.lastDay());
        }
        var kc = call("MS3", "CROP", () -> crops.getDailyKc(plantingId, from.toString(), to.toString(), token));
        var dailyKc = SeasonInputChecks.dailyKc(kc, season, from, to);
        var plot = call("MS1", "FARM", () -> farms.getPlot(season.plotId(), token));
        SeasonInputChecks.plot(plot, season);
        var climate = call("MS2", "CLIMATE", () -> climates.getHistoricalClimate(plot.latitude(), plot.longitude(), token));
        var pastEt0 = SeasonInputChecks.climate(climate);

        // One demonstration input is enough to make the whole result a demonstration.
        boolean demoData = Boolean.TRUE.equals(kc.demoData()) || Boolean.TRUE.equals(plot.demoData()) || climate.demoData();
        return new SeasonInputs(plantingId, season.plotId(), season.farmId(), season.cropCode(), kc.profileVersion(),
                kc.source(), season.firstDay(), season.lastDay(), plot.areaM2(), plot.efficiencyFraction(),
                plot.latitude(), plot.longitude(), climate.provider(), climate.fromYear(), climate.toYear(),
                climate.computedAt(), demoData, dailyKc, pastEt0);
    }

    /** Step 2: only arithmetic. A missing past ET0 stops the calculation. */
    List<SeasonMonth> calculate(SeasonInputs inputs, SeasonScenario scenario) {
        List<SeasonMonth> result = new ArrayList<>();
        inputs.dailyKc().forEach((month, dailyKc) -> {
            var pastEt0 = SeasonInputChecks.pastEt0(inputs, scenario, month);
            if (pastEt0 == null) {
                throw new SeasonDataException(HttpStatus.UNPROCESSABLE_CONTENT, "ET0_MISSING",
                        "ET0_MISSING: no past ET0 for " + month, List.of("et0 " + scenario + " " + month));
            }
            var demand = calculator.calculateMonth(pastEt0, month.lengthOfMonth(), dailyKc, inputs.areaM2(),
                    inputs.efficiencyFraction());
            result.add(new SeasonMonth(scenario, month, dailyKc.size(), pastEt0, demand.et0Mm(), demand.meanKc(),
                    demand.etcMm(), demand.cropUseM3(), demand.grossM3()));
        });
        return result;
    }

    private static <T> T call(String service, String source, Supplier<T> request) {
        try {
            return request.get();
        } catch (FeignException error) {
            String message = service + " did not give the data for this scenario";
            throw switch (error.status()) {
                case 401 -> new SeasonDataException(HttpStatus.UNAUTHORIZED, source + "_UNAUTHORIZED", message);
                case 403 -> new SeasonDataException(HttpStatus.FORBIDDEN, source + "_NOT_OWNED", message);
                case 404 -> new SeasonDataException(HttpStatus.NOT_FOUND, source + "_NOT_FOUND", message);
                case 422 -> new SeasonDataException(HttpStatus.UNPROCESSABLE_CONTENT, source + "_DATA_REFUSED", message);
                default -> new SeasonDataException(HttpStatus.SERVICE_UNAVAILABLE, source + "_SERVICE_UNAVAILABLE", message);
            };
        }
    }

    private static SeasonDataException invalidRequest(String message) {
        return new SeasonDataException(HttpStatus.BAD_REQUEST, "INVALID_SEASON_REQUEST", message);
    }

    private static LocalDate later(LocalDate a, LocalDate b) { return a.isAfter(b) ? a : b; }

    private static LocalDate earlier(LocalDate a, LocalDate b) { return a.isBefore(b) ? a : b; }
}
