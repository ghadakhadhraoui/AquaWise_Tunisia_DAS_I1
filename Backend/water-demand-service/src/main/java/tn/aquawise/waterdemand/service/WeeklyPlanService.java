package tn.aquawise.waterdemand.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tn.aquawise.waterdemand.calculator.WaterDemandCalculator;
import tn.aquawise.waterdemand.dto.request.WeeklyPlanRequest;
import tn.aquawise.waterdemand.dto.request.WeeklyPlanUpdateRequest;
import tn.aquawise.waterdemand.dto.response.WeeklyPlanResponse;
import tn.aquawise.waterdemand.entity.WeekPlan;
import tn.aquawise.waterdemand.exception.ApiException;
import tn.aquawise.waterdemand.exception.ProviderException;
import tn.aquawise.waterdemand.messaging.publisher.PlanOutbox;
import tn.aquawise.waterdemand.repository.WeeklyPlanStore;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Weekly water plan (1 to 7 days). Order of the work:
 * 1. check the request; 2. MS3 gives the daily Kc; 3. MS1 gives the plot; 4. MS2 gives ET0 and rain;
 * 5. calculate each day; 6. save plan + days + event in one transaction; 7. send the event to RabbitMQ.
 * A failure at steps 1 to 5 saves nothing: there is never a partial plan.
 */
@Service
public class WeeklyPlanService {
    private static final LocalDate FIRST_DATE = LocalDate.of(1000, 1, 1);
    private static final LocalDate LAST_DATE = LocalDate.of(9999, 12, 31);

    private final ObjectProvider<WeeklyPlanProvider> providers;
    private final WeeklyPlanStore store;
    private final PlanOutbox outbox;
    private final WaterDemandCalculator calculator;

    public WeeklyPlanService(ObjectProvider<WeeklyPlanProvider> providers, WeeklyPlanStore store, PlanOutbox outbox,
                             WaterDemandCalculator calculator) {
        this.providers = providers;
        this.store = store;
        this.outbox = outbox;
        this.calculator = calculator;
    }

    public WeeklyPlanResponse create(String owner, WeeklyPlanRequest request) {
        LocalDate end = endDate(request);
        List<LocalDate> dates = request.startDate().datesUntil(end.plusDays(1)).toList();
        WeeklyPlanProvider provider = providers.getIfAvailable();
        if (provider == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDERS_NOT_CONFIGURED",
                    "Weekly plan data providers are unavailable.");
        }

        var planting = fetch("CROP", () -> provider.planting(request.plantingId(), request.startDate(), end, owner));
        if (planting == null || planting.plotId() == null || planting.farmId() == null
                || !textFits(planting.cropCode(), 100) || planting.cropProfileVersion() < 1) {
            throw missing("PLANTING_DATA_MISSING", "Planting details are incomplete.", List.of("planting"));
        }
        List<String> missingKc = dates.stream().filter(date -> value(planting.dailyKc(), date) == null)
                .map(date -> "kc " + date).toList();
        if (!missingKc.isEmpty()) {
            throw missing("KC_MISSING", "No Kc for one or more days.", missingKc);
        }
        dates.forEach(date -> nonNegative(value(planting.dailyKc(), date), "kc " + date));

        var plot = fetch("FARM", () -> provider.plot(planting.plotId(), planting.farmId(), owner));
        if (plot == null || plot.areaM2() == null || plot.location() == null
                || plot.location().latitude() == null || plot.location().longitude() == null) {
            throw missing("PLOT_DATA_MISSING", "Plot area or coordinates are missing.", List.of("plot"));
        }
        if (plot.areaM2().signum() <= 0) {
            throw invalidProviderData("areaM2");
        }
        var location = plot.location();
        if (location.latitude().abs().compareTo(BigDecimal.valueOf(90)) > 0
                || location.longitude().abs().compareTo(BigDecimal.valueOf(180)) > 0) {
            throw invalidProviderData("location");
        }
        BigDecimal area = persistable(plot.areaM2(), "areaM2");
        BigDecimal efficiency = plot.efficiencyFraction();
        if (efficiency != null) {
            if (efficiency.signum() <= 0 || efficiency.compareTo(BigDecimal.ONE) > 0) {
                throw invalidProviderData("efficiencyFraction");
            }
            efficiency = persistable(efficiency, "efficiencyFraction");
        }

        var weather = fetch("WEATHER", () -> provider.weather(location, request.startDate(), end, owner));
        if (weather == null || !textFits(weather.provider(), 255) || weather.fetchedAt() == null
                || weather.stale() == null) {
            throw missing("WEATHER_PROVENANCE_MISSING", "Weather provenance is incomplete.", List.of("weather"));
        }
        List<String> missingEt0 = dates.stream()
                .filter(date -> value(weather.days(), date) == null || value(weather.days(), date).et0Mm() == null)
                .map(date -> "et0Mm " + date).toList();
        if (!missingEt0.isEmpty()) {
            throw missing("ET0_MISSING", "No ET0 for one or more days.", missingEt0);
        }
        List<String> missingRain = dates.stream().filter(date -> value(weather.days(), date).rainMm() == null)
                .map(date -> "rainMm " + date).toList();
        if (!missingRain.isEmpty()) {
            throw missing("RAIN_MISSING", "No rainfall value for one or more days.", missingRain);
        }

        BigDecimal declaredEfficiency = efficiency;
        List<WeeklyPlanResponse.Day> days = dates.stream().map(date -> day(date, value(weather.days(), date),
                planting.dailyKc().get(date), area, declaredEfficiency)).toList();
        var inputs = new WeeklyPlanResponse.Inputs(area, efficiency, efficiency == null ? "UNKNOWN" : "DECLARED",
                planting.cropCode(), planting.cropProfileVersion(), weather.provider(), weather.fetchedAt(),
                weather.stale(), "FORECAST");
        var saved = store.save(owner, request, end, planting.plotId(), planting.farmId(), inputs, days,
                planting.demoData() || plot.demoData() || weather.demoData());
        outbox.send(saved.estimate().getEventId());
        return WeeklyPlanMapper.toResponse(saved);
    }

    public WeeklyPlanResponse get(String owner, UUID planId) {
        return WeeklyPlanMapper.toResponse(store.latest(ownedPlan(owner, planId)));
    }

    public List<WeeklyPlanResponse> ofPlot(String owner, UUID plotId) {
        return store.plansOfPlot(owner, plotId).stream()
                .map(plan -> WeeklyPlanMapper.toResponse(store.latest(plan))).toList();
    }

    /** All revisions of an owned plan, oldest first: nothing is ever overwritten. */
    public List<WeeklyPlanResponse> revisions(String owner, UUID planId) {
        return store.allRevisions(ownedPlan(owner, planId)).stream().map(WeeklyPlanMapper::toResponse).toList();
    }

    /**
     * UPDATE: calculates the plan again with fresh MS1, MS2 and MS3 data and a new day count.
     * The result is a new revision of the same plan, and MS5 and MS6 receive water.plan.revised.
     */
    public WeeklyPlanResponse update(String owner, UUID planId, WeeklyPlanUpdateRequest request) {
        WeekPlan plan = ownedPlan(owner, planId);
        Integer days = request == null ? null : request.days();
        return create(owner, new WeeklyPlanRequest(plan.getPlantingId(), plan.getStartDate(), days));
    }

    /** DELETE (soft): the plan is hidden from the API, its history stays, and water.plan.deleted is published. */
    public void delete(String owner, UUID planId) {
        ownedPlan(owner, planId);
        outbox.send(store.delete(planId));
    }

    /** 404 when the plan does not exist or was deleted, 403 when it belongs to someone else. */
    private WeekPlan ownedPlan(String owner, UUID planId) {
        WeekPlan plan = store.findPlan(planId).filter(found -> !found.isDeleted()).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "The water plan was not found."));
        if (!plan.isOwnedBy(owner)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "PLAN_NOT_OWNED", "This water plan belongs to another user.");
        }
        return plan;
    }

    private WeeklyPlanResponse.Day day(LocalDate date, WeeklyPlanProvider.WeatherDay weather, BigDecimal kc,
                                       BigDecimal area, BigDecimal efficiency) {
        BigDecimal et0 = nonNegative(weather.et0Mm(), "et0Mm " + date);
        BigDecimal rain = nonNegative(weather.rainMm(), "rainMm " + date);
        var demand = calculator.calculateDay(et0, kc, area, efficiency);
        return new WeeklyPlanResponse.Day(date, et0, persistable(kc, "kc " + date), rain,
                persistable(demand.etcMm(), "etcMm " + date),
                persistable(demand.cropUseM3(), "cropUseM3 " + date),
                demand.grossM3() == null ? null : persistable(demand.grossM3(), "grossM3 " + date),
                efficiency == null ? "UNKNOWN" : "ESTIMATED");
    }

    private static LocalDate endDate(WeeklyPlanRequest request) {
        if (request == null || request.plantingId() == null || request.startDate() == null
                || request.days() == null || request.days() < 1 || request.days() > 7) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WEEK_REQUEST",
                    "Supply a planting UUID, an ISO start date and a day count from 1 to 7.");
        }
        LocalDate start = request.startDate();
        if (start.isBefore(FIRST_DATE) || start.isAfter(LAST_DATE.minusDays(request.days() - 1L))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE",
                    "The plan dates must fit the database date range.");
        }
        return start.plusDays(request.days() - 1L);
    }

    /** Turns a provider failure into an HTTP error with a code that names the provider. */
    private static <T> T fetch(String source, Supplier<T> call) {
        try {
            return call.get();
        } catch (ProviderException failure) {
            throw switch (failure.kind()) {
                case UNAUTHORIZED -> new ApiException(HttpStatus.UNAUTHORIZED, source + "_UNAUTHORIZED",
                        "Authentication is required by a data provider.");
                case FORBIDDEN -> new ApiException(HttpStatus.FORBIDDEN, source + "_NOT_OWNED",
                        "Access to the requested data was denied.");
                case NOT_FOUND -> new ApiException(HttpStatus.NOT_FOUND, source + "_NOT_FOUND",
                        "The provider could not find the requested data.");
                case INVALID_DATA -> missing(source + "_INVALID_DATA",
                        "The provider did not return compatible data for the requested plan.", failure.missing());
                case UNAVAILABLE -> new ApiException(HttpStatus.SERVICE_UNAVAILABLE, switch (source) {
                    case "CROP" -> "CROP_SERVICE_UNAVAILABLE";
                    case "FARM" -> "FARM_SERVICE_UNAVAILABLE";
                    default -> "WEATHER_UNAVAILABLE";
                }, "A required data provider is unavailable.");
            };
        }
    }

    private static boolean textFits(String text, int limit) {
        return text != null && !text.isBlank() && text.length() <= limit;
    }

    private static <T> T value(Map<LocalDate, T> map, LocalDate date) {
        return map == null ? null : map.get(date);
    }

    private static BigDecimal nonNegative(BigDecimal value, String field) {
        if (value.signum() < 0) {
            throw invalidProviderData(field);
        }
        return persistable(value, field);
    }

    /** The database columns keep 35 digits before and 30 after the decimal point. */
    private static BigDecimal persistable(BigDecimal value, String field) {
        BigDecimal normalized = value.stripTrailingZeros();
        if (normalized.scale() > 30 || (long) normalized.precision() - normalized.scale() > 35) {
            throw invalidProviderData(field);
        }
        return normalized;
    }

    private static ApiException invalidProviderData(String field) {
        return missing("INVALID_PROVIDER_DATA", "A provider value is outside the supported range.", List.of(field));
    }

    private static ApiException missing(String code, String message, List<String> fields) {
        return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, code, message, fields);
    }
}
