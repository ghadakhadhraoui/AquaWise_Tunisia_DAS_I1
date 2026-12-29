package tn.aquawise.waterdemand.weekly;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tn.aquawise.waterdemand.PlanOutbox;
import tn.aquawise.waterdemand.calculator.WaterDemandCalculator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

@Service
class WeeklyPlanService {
    private static final LocalDate FIRST_DATE = LocalDate.of(1000, 1, 1);
    private static final LocalDate LAST_DATE = LocalDate.of(9999, 12, 31);

    private final WaterDemandCalculator calculator = new WaterDemandCalculator();
    private final ObjectProvider<WeeklyPlanProvider> providers;
    private final WeeklyPlanStore store;
    private final PlanOutbox outbox;

    WeeklyPlanService(ObjectProvider<WeeklyPlanProvider> providers, WeeklyPlanStore store, PlanOutbox outbox) {
        this.outbox = outbox;
        this.providers = providers;
        this.store = store;
    }

    private WeeklyPlanProvider requireProvider() {
        WeeklyPlanProvider provider = providers.getIfAvailable();
        if (provider == null) {
            throw new WeeklyPlanException(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDERS_NOT_CONFIGURED",
                    "Weekly plan data providers are unavailable.");
        }
        return provider;
    }

    WeeklyPlan create(String owner, WeeklyPlan.Request request) {
        LocalDate end = endDate(request);
        List<LocalDate> dates = request.startDate().datesUntil(end.plusDays(1)).toList();
        WeeklyPlanProvider provider = requireProvider();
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
        List<WeeklyPlan.Day> days = dates.stream().map(date -> day(date, value(weather.days(), date),
                planting.dailyKc().get(date), area, declaredEfficiency)).toList();
        var inputs = new WeeklyPlan.Inputs(area, efficiency, efficiency == null ? "UNKNOWN" : "DECLARED",
                planting.cropCode(), planting.cropProfileVersion(), weather.provider(), weather.fetchedAt(),
                weather.stale(), "FORECAST");
        WeeklyPlan plan = store.save(owner, request, end, planting, inputs, days,
                planting.demoData() || plot.demoData() || weather.demoData());
        outbox.send(store.event(plan.planId()));
        return plan;
    }

    List<WeeklyPlan> ofPlot(String owner, UUID plotId) {
        fetch("FARM", () -> { requireProvider().verifyPlot(plotId, owner); return true; });
        return store.ofPlot(owner, plotId);
    }

    WeeklyPlan get(String owner, UUID planId) {
        return store.get(owner, planId);
    }

    private WeeklyPlan.Day day(LocalDate date, WeeklyPlanProvider.WeatherDay weather, BigDecimal kc,
                               BigDecimal area, BigDecimal efficiency) {
        BigDecimal et0 = nonNegative(weather.et0Mm(), "et0Mm " + date);
        BigDecimal rain = nonNegative(weather.rainMm(), "rainMm " + date);
        var demand = calculator.calculateDay(et0, kc, area, efficiency);
        return new WeeklyPlan.Day(date, et0, persistable(kc, "kc " + date), rain,
                persistable(demand.etcMm(), "etcMm " + date),
                persistable(demand.cropUseM3(), "cropUseM3 " + date),
                demand.grossM3() == null ? null : persistable(demand.grossM3(), "grossM3 " + date),
                efficiency == null ? "UNKNOWN" : "ESTIMATED");
    }

    private static LocalDate endDate(WeeklyPlan.Request request) {
        if (request == null || request.plantingId() == null || request.startDate() == null
                || request.days() == null || request.days() < 1 || request.days() > 7) {
            throw new WeeklyPlanException(HttpStatus.BAD_REQUEST, "INVALID_WEEK_REQUEST",
                    "Supply a planting UUID, an ISO start date and a day count from 1 to 7.");
        }
        LocalDate start = request.startDate();
        if (start.isBefore(FIRST_DATE) || start.isAfter(LAST_DATE.minusDays(request.days() - 1L))) {
            throw new WeeklyPlanException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE",
                    "The plan dates must fit the database date range.");
        }
        return start.plusDays(request.days() - 1L);
    }

    private static <T> T fetch(String source, Supplier<T> call) {
        try {
            return call.get();
        } catch (WeeklyPlanProvider.Failure failure) {
            throw switch (failure.kind()) {
                case UNAUTHORIZED -> new WeeklyPlanException(HttpStatus.UNAUTHORIZED, source + "_UNAUTHORIZED",
                        "Authentication is required by a data provider.");
                case FORBIDDEN -> new WeeklyPlanException(HttpStatus.FORBIDDEN, source + "_NOT_OWNED",
                        "Access to the requested data was denied.");
                case NOT_FOUND -> new WeeklyPlanException(HttpStatus.NOT_FOUND, source + "_NOT_FOUND",
                        "The provider could not find the requested data.");
                case INVALID_DATA -> missing(source + "_INVALID_DATA",
                        "The provider did not return compatible data for the requested plan.", failure.missing());
                case UNAVAILABLE -> new WeeklyPlanException(HttpStatus.SERVICE_UNAVAILABLE, switch (source) {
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

    private static BigDecimal persistable(BigDecimal value, String field) {
        BigDecimal normalized = value.stripTrailingZeros();
        if (normalized.scale() > 30 || (long) normalized.precision() - normalized.scale() > 35) {
            throw invalidProviderData(field);
        }
        return normalized;
    }

    private static WeeklyPlanException invalidProviderData(String field) {
        return missing("INVALID_PROVIDER_DATA", "A provider value is outside the supported range.", List.of(field));
    }

    private static WeeklyPlanException missing(String code, String message, List<String> fields) {
        return new WeeklyPlanException(HttpStatus.UNPROCESSABLE_CONTENT, code, message, fields);
    }
}
