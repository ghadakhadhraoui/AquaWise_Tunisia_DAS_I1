package tn.aquawise.environment.alerts;

import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.environment.DailyWeather;
import tn.aquawise.environment.DailyWeatherService;
import tn.aquawise.environment.CurrentUser;
import tn.aquawise.environment.FarmDirectory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

/** Manages forecast alerts and compares them with the next seven days of weather. */
@Service
public class ForecastAlertService {
    private static final int DAYS = 7;
    private final ForecastAlertRepository alerts;
    private final NotificationRepository notifications;
    private final DailyWeatherService weather;
    private final FarmDirectory farms;
    private final TransactionTemplate transaction;
    private final AlertEngine engine = new AlertEngine();

    public ForecastAlertService(ForecastAlertRepository alerts, NotificationRepository notifications,
                                DailyWeatherService weather, FarmDirectory farms, TransactionTemplate transaction) {
        this.alerts = alerts;
        this.notifications = notifications;
        this.weather = weather;
        this.farms = farms;
        this.transaction = transaction;
    }

    public record AlertRequest(@NotBlank @Size(max = 80) String name, @NotNull AlertType type,
                               @NotNull @Digits(integer = 3, fraction = 3) BigDecimal threshold,
                               @NotNull Boolean enabled, Long version) { }
    /** UNKNOWN means that weather values are missing, so the absence of a risk is not proven. */
    public enum Status { DISABLED, RISK, CLEAR, UNKNOWN }
    public record Result(UUID alertId, Status status, List<AlertEngine.Match> matches) { }
    public record Report(UUID farmId, DailyWeather forecast, int notificationsCreated, List<Result> results) { }

    // ---- CRUD ----

    public List<ForecastAlert> list(UUID farmId) {
        farms.findById(farmId);
        return alerts.findByFarmIdAndOwnerSubOrderByCreatedAtDesc(farmId, CurrentUser.id());
    }

    public ForecastAlert get(UUID farmId, UUID id) {
        farms.findById(farmId);
        return ofFarm(alerts.findById(id), farmId);
    }

    public ForecastAlert create(UUID farmId, AlertRequest request) {
        farms.findById(farmId);
        AlertEngine.validateThreshold(request.type(), request.threshold());
        ForecastAlert alert = new ForecastAlert();
        alert.farmId = farmId;
        alert.ownerSub = CurrentUser.id();
        apply(alert, request);
        return alerts.save(alert);
    }

    public ForecastAlert update(UUID farmId, UUID id, AlertRequest request) {
        farms.findById(farmId);
        AlertEngine.validateThreshold(request.type(), request.threshold());
        return transaction.execute(status -> {
            ForecastAlert alert = ofFarm(alerts.lockById(id), farmId);
            if (request.version() != null && !request.version().equals(alert.version)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This alert changed; reload before editing");
            }
            boolean changed = alert.type != request.type() || alert.threshold.compareTo(request.threshold()) != 0;
            if (changed || !request.enabled()) alert.notified = false;
            String oldName = alert.name;
            apply(alert, request);
            if (!oldName.equals(alert.name)) {
                // The notifications already sent show the new name too.
                List<Notification> sent = new ArrayList<>(notifications.findByForecastAlertId(alert.id));
                sent.addAll(notifications.oldForecastNotices(alert.ownerSub, farmId, oldName));
                for (Notification notification : sent) { notification.title = alert.name; notification.forecastAlertId = alert.id; }
                notifications.saveAll(sent);
            }
            return alerts.saveAndFlush(alert);
        });
    }

    public void delete(UUID farmId, UUID id) {
        alerts.delete(get(farmId, id));
    }

    private static void apply(ForecastAlert alert, AlertRequest request) {
        alert.name = request.name().trim();
        alert.type = request.type();
        alert.threshold = request.threshold();
        alert.enabled = request.enabled();
    }

    private static ForecastAlert ofFarm(Optional<ForecastAlert> found, UUID farmId) {
        return found.filter(alert -> alert.farmId.equals(farmId) && CurrentUser.id().equals(alert.ownerSub))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Forecast alert not found"));
    }

    // ---- Forecast ----

    /** Read-only: shows the risks without creating notifications. */
    public Report report(UUID farmId) {
        DailyWeather forecast = forecast(farmId);
        return new Report(farmId, forecast, 0,
                list(farmId).stream().map(alert -> evaluate(alert, forecast)).toList());
    }

    /** Creates one notification when a risk appears, and none again until that risk has gone. */
    public Report check(UUID farmId) { return check(farms.findById(farmId), CurrentUser.id()); }

    private Report check(FarmDirectory.FarmReference place, String owner) {
        UUID farmId = place.id();
        DailyWeather forecast = weather.nextDays(place.latitude(), place.longitude(), DAYS);
        return transaction.execute(status -> {
            int created = 0;
            List<Result> results = new ArrayList<>();
            for (ForecastAlert alert : alerts.lockByFarm(farmId)) {
                if (!owner.equals(alert.ownerSub)) continue;
                Result result = evaluate(alert, forecast);
                results.add(result);
                if (result.status() == Status.RISK && !alert.notified) {
                    notifications.save(notification(alert, result.matches(), forecast, place));
                    alert.notified = true;
                    alerts.save(alert);
                    created++;
                } else if (result.status() == Status.CLEAR && alert.notified) {
                    alert.notified = false;
                    alerts.save(alert);
                }
            }
            return new Report(farmId, forecast, created, results);
        });
    }

    /** Used by the hourly check. */
    public void checkAllFarms() {
        RuntimeException failure = null;
        for (var target : alerts.enabledTargets()) {
            try {
                var place = farms.monitoringPlot(target.getFarmId(), target.getOwnerSub());
                if (place != null) check(place, target.getOwnerSub());
            }
            catch (RuntimeException error) { failure = error; } // The other farms are still checked.
        }
        if (failure != null) throw failure;
    }

    private DailyWeather forecast(UUID farmId) {
        var farm = farms.findById(farmId);
        return weather.nextDays(farm.latitude(), farm.longitude(), DAYS);
    }

    private Result evaluate(ForecastAlert alert, DailyWeather forecast) {
        if (!alert.enabled) return new Result(alert.id, Status.DISABLED, List.of());
        Map<LocalDate, AlertEngine.ForecastDay> days = new LinkedHashMap<>();
        forecast.days().forEach(day -> days.put(day.date(), new AlertEngine.ForecastDay(day.temperatureC(), day.rainMm())));
        var matches = engine.evaluate(alert.type, alert.threshold, forecast.days().get(0).date(), days);
        if (!matches.isEmpty()) return new Result(alert.id, Status.RISK, matches);
        return new Result(alert.id, isIncomplete(alert, forecast) ? Status.UNKNOWN : Status.CLEAR, List.of());
    }

    private static boolean isIncomplete(ForecastAlert alert, DailyWeather forecast) {
        return switch (alert.type) {
            case HIGH_TEMPERATURE -> forecast.days().stream().anyMatch(day -> day.temperatureC() == null);
            case HEAVY_RAINFALL -> forecast.days().stream().anyMatch(day -> day.rainMm() == null);
            case PROLONGED_DRY_WEATHER -> {
                var period = forecast.days().subList(0, Math.min(alert.threshold.intValue(), forecast.days().size()));
                // One known rainy day is enough to rule out a dry spell.
                boolean rainy = period.stream().anyMatch(day -> day.rainMm() != null
                        && day.rainMm().compareTo(BigDecimal.ONE) >= 0);
                yield !rainy && period.stream().anyMatch(day -> day.rainMm() == null);
            }
        };
    }

    private Notification notification(ForecastAlert alert, List<AlertEngine.Match> matches, DailyWeather forecast, FarmDirectory.FarmReference farm) {
        var first = matches.get(0);
        String limit = alert.threshold.stripTrailingZeros().toPlainString();
        String risk = switch (alert.type) {
            case HIGH_TEMPERATURE -> first.forecastValue().toPlainString() + " °C forecast on "
                    + first.forecastStart() + " (your limit: " + limit + " °C)";
            case HEAVY_RAINFALL -> first.forecastValue().toPlainString() + " mm of rain forecast on "
                    + first.forecastStart() + " (your limit: " + limit + " mm)";
            case PROLONGED_DRY_WEATHER -> "less than 1 mm of rain a day forecast from "
                    + first.forecastStart() + " to " + first.forecastEnd() + " (" + limit + " days)";
        };

        Notification notification = new Notification();
        notification.alertId = UUID.randomUUID(); // Each notice is its own event; there is no EnvironmentalAlert row.
        notification.farmId = farm.id();
        notification.ownerSub = alert.ownerSub;
        notification.plotId = farm.plotId();
        notification.forecastAlertId = alert.id;
        notification.title = alert.name;
        notification.message = farm.name() + ": " + (forecast.demoData() ? "simulated forecast, " : "") + risk
                + ". Source: " + forecast.provider() + ".";
        notification.createdAt = Instant.now();
        notification.demoData = forecast.demoData();
        return notification;
    }
}
