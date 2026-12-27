package tn.aquawise.environment.alerts;

import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.environment.CurrentUser;
import tn.aquawise.environment.FarmDirectory;
import tn.aquawise.environment.PlotEnvironment;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.function.Function;
import java.util.*;

@Service
@Transactional
public class AlertService {
    private final AlertRuleRepository rules;
    private final EnvironmentalAlertRepository alerts;
    private final NotificationRepository notifications;
    private final PlotEnvironment environment;
    private final FarmDirectory farms;

    public AlertService(AlertRuleRepository rules, EnvironmentalAlertRepository alerts,
                        NotificationRepository notifications, PlotEnvironment environment, FarmDirectory farms) {
        this.rules = rules; this.alerts = alerts; this.notifications = notifications; this.environment = environment;
        this.farms = farms;
    }

    public record RuleRequest(@NotNull UUID plotId, @NotBlank @Size(max = 80) String name,
                              @NotNull AlertRule.Metric metric, @NotNull AlertEngine.Operator operator,
                              @NotNull @Digits(integer = 6, fraction = 3) BigDecimal threshold,
                              @NotNull Boolean enabled, Long version) { }
    public record Evaluation(UUID plotId, int generated, int resolved, int skippedMissing, boolean demoData) { }
    public record FarmEvaluation(UUID farmId, int generated, int resolved, int skippedMissing, boolean demoData) { }
    public record ConditionRequest(@NotBlank @Size(max = 80) String name,
                                   @NotNull @io.swagger.v3.oas.annotations.media.Schema(example = "TEMPERATURE_C",
                                           allowableValues = {"TEMPERATURE_C", "DAILY_MAX_TEMPERATURE_C", "DAILY_RAIN_MM", "WIND_SPEED_KMH", "HUMIDITY_PERCENT", "ET0_MM"}) AlertRule.Metric metric,
                                   @NotNull @io.swagger.v3.oas.annotations.media.Schema(example = "GT", allowableValues = {"GT", "GTE", "LT", "LTE"}) AlertEngine.Operator operator,
                                   @NotNull @Digits(integer = 6, fraction = 3) @io.swagger.v3.oas.annotations.media.Schema(example = "35") BigDecimal threshold,
                                   @NotNull Boolean enabled, Long version) { }

    private RuleRequest conditionRequest(UUID farmId, ConditionRequest request) {
        var farm = farms.findById(farmId);
        if (request.metric() == AlertRule.Metric.SOIL_PH) throw bad("Choose a weather metric; soil pH is not a weather condition");
        if (request.operator() == AlertEngine.Operator.EQ) throw bad("Weather conditions support GT, GTE, LT and LTE");
        return new RuleRequest(farm.plotId(), request.name(), request.metric(), request.operator(),
                request.threshold(), request.enabled(), request.version());
    }
    public AlertRule createCondition(UUID farmId, ConditionRequest request) {
        AlertRule rule = create(conditionRequest(farmId, request));
        rule.farmId = farmId;
        return rules.saveAndFlush(rule);
    }
    public List<AlertRule> conditions(UUID farmId) {
        farms.findById(farmId); return mine(rules.findByFarmIdOrderByCreatedAtDesc(farmId), rule -> rule.ownerSub);
    }
    public AlertRule condition(UUID farmId, UUID id) {
        farms.findById(farmId);
        AlertRule rule = rule(id);
        if (!farmId.equals(rule.farmId)) throw missing("Condition for this farm");
        return rule;
    }
    public AlertRule updateCondition(UUID farmId, UUID id, ConditionRequest request) {
        condition(farmId, id); return update(id, conditionRequest(farmId, request));
    }
    public void deleteCondition(UUID farmId, UUID id) { condition(farmId, id); delete(id); }
    public FarmEvaluation evaluateFarm(UUID farmId) {
        var result = evaluate(farms.findById(farmId).plotId(), farmId);
        return new FarmEvaluation(farmId, result.generated(), result.resolved(), result.skippedMissing(), result.demoData());
    }
    public List<EnvironmentalAlert> farmAlerts(UUID farmId) {
        return alerts(farms.findById(farmId).plotId(), null).stream().filter(item -> farmId.equals(item.farmId)).toList();
    }
    public List<Notification> farmNotifications(UUID farmId, boolean unread) {
        return notifications(farms.findById(farmId).plotId(), unread).stream().filter(item -> farmId.equals(item.farmId)).toList();
    }
    public long farmUnreadCount(UUID farmId) { return farmNotifications(farmId, true).size(); }
    public void markFarmRead(UUID farmId) {
        for (Notification item : farmNotifications(farmId, true)) { item.read = true; item.readAt = Instant.now(); }
    }

    public AlertRule create(RuleRequest request) {
        validate(request);
        AlertRule rule = new AlertRule();
        rule.ownerSub = CurrentUser.id();
        apply(rule, request);
        return rules.save(rule);
    }

    public List<AlertRule> rules(UUID plotId) {
        if (plotId != null) { farms.findByPlotId(plotId); return mine(rules.findByPlotIdOrderByCreatedAtDesc(plotId), rule -> rule.ownerSub); }
        return mine(rules.findAll(org.springframework.data.domain.Sort.by("createdAt").descending()), rule -> rule.ownerSub);
    }

    public AlertRule rule(UUID id) { return own(rules.findById(id), rule -> rule.ownerSub, "Rule"); }

    public AlertRule update(UUID id, RuleRequest request) {
        validate(request);
        AlertRule rule = own(rules.lockById(id), item -> item.ownerSub, "Rule");
        if (!rule.plotId.equals(request.plotId())) throw bad("A rule cannot be moved to another plot");
        if (request.version() != null && !request.version().equals(rule.version))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Rule changed; reload before editing");
        boolean changed = rule.metric != request.metric() || rule.operator != request.operator()
                || rule.threshold.compareTo(request.threshold()) != 0;
        if (!request.enabled() || changed) resolveRule(id, request.enabled() ? "Rule configuration changed" : "Rule disabled");
        apply(rule, request);
        rename(rule);
        return rules.saveAndFlush(rule);
    }

    /** The alerts and notifications already sent keep their values, but show the new name of their condition. */
    private void rename(AlertRule rule) {
        var sent = alerts.findByRuleId(rule.id).stream().filter(alert -> !rule.name.equals(alert.ruleName)).toList();
        Map<UUID, EnvironmentalAlert> byId = new HashMap<>();
        for (EnvironmentalAlert alert : sent) {
            alert.message = alert.message.replace(alert.ruleName + " — ", rule.name + " — ");
            alert.ruleName = rule.name;
            byId.put(alert.id, alert);
        }
        for (Notification notification : notifications.findByAlertIdIn(byId.keySet())) {
            notification.title = rule.name;
            notification.message = byId.get(notification.alertId).message;
        }
    }

    public void delete(UUID id) {
        AlertRule rule = own(rules.lockById(id), item -> item.ownerSub, "Rule");
        resolveRule(id, "Rule deleted");
        rules.delete(rule);
    }

    private void validate(RuleRequest request) {
        farms.findByPlotId(request.plotId());
        boolean temperature = request.metric() == AlertRule.Metric.TEMPERATURE_C || request.metric() == AlertRule.Metric.DAILY_MAX_TEMPERATURE_C;
        if (temperature) {
            try { AlertEngine.validateThreshold(AlertType.HIGH_TEMPERATURE, request.threshold()); }
            catch (IllegalArgumentException error) { throw bad("Temperature threshold must be between -20 and 60 °C"); }
        } else if (request.threshold().signum() < 0) throw bad("Threshold must not be negative");
        if (request.metric() == AlertRule.Metric.HUMIDITY_PERCENT && request.threshold().compareTo(new BigDecimal("100")) > 0)
            throw bad("Humidity must be between 0 and 100 percent");
        if (request.metric() == AlertRule.Metric.DAILY_RAIN_MM && request.threshold().compareTo(new BigDecimal("500")) > 0)
            throw bad("Daily rainfall threshold must be between 0 and 500 mm/day");
        if (request.metric() == AlertRule.Metric.WIND_SPEED_KMH && request.threshold().compareTo(new BigDecimal("300")) > 0)
            throw bad("Wind speed threshold must be between 0 and 300 km/h");
        if (request.metric() == AlertRule.Metric.SOIL_PH && request.threshold().compareTo(new BigDecimal("14")) > 0)
            throw bad("Soil pH must be between 0 and 14");
    }

    private void apply(AlertRule rule, RuleRequest request) {
        rule.plotId = request.plotId(); rule.name = request.name().trim(); rule.metric = request.metric();
        rule.operator = request.operator(); rule.threshold = request.threshold(); rule.enabled = request.enabled();
    }

    public Evaluation evaluatePlot(UUID plotId) {
        return evaluate(plotId, null);
    }
    private Evaluation evaluate(UUID plotId, UUID farmId) {
        var data = environment.observations(plotId);
        int generated = 0, resolved = 0, skipped = 0;
        // Lock rules in a stable order; overlapping refreshes cannot create duplicate active alerts.
        for (AlertRule rule : rules.lockByPlot(plotId)) {
            if (!CurrentUser.id().equals(rule.ownerSub) || farmId != null && !farmId.equals(rule.farmId)) continue;
            var active = alerts.findByActiveRuleId(rule.id);
            if (!rule.enabled) {
                if (active.isPresent()) { resolve(active.get(), "Rule disabled"); resolved++; }
                continue;
            }
            BigDecimal value = switch (rule.metric) {
                case ET0_MM -> data.weatherSnapshot() == null ? null : data.weatherSnapshot().et0Mm();
                case SOIL_PH -> data.soilObservation() == null ? null : data.soilObservation().pH();
                case TEMPERATURE_C -> data.weatherSnapshot() == null ? null : data.weatherSnapshot().temperatureC();
                case DAILY_MAX_TEMPERATURE_C -> data.weatherSnapshot() == null ? null : data.weatherSnapshot().dailyMaximumTemperatureC();
                case DAILY_RAIN_MM -> data.weatherSnapshot() == null ? null : data.weatherSnapshot().dailyRainMm();
                case WIND_SPEED_KMH -> data.weatherSnapshot() == null ? null : data.weatherSnapshot().windSpeedKmh();
                case HUMIDITY_PERCENT -> data.weatherSnapshot() == null ? null : data.weatherSnapshot().humidityPercent();
            };
            if (value == null) { skipped++; continue; } // Unknown is not zero and does not resolve an alert.
            if (!AlertEngine.compare(value, rule.threshold, rule.operator)) {
                if (active.isPresent()) { resolve(active.get(), "Condition returned to normal"); resolved++; }
                continue;
            }
            if (active.isPresent()) continue;
            EnvironmentalAlert alert = new EnvironmentalAlert();
            alert.farmId = rule.farmId;
            alert.ownerSub = rule.ownerSub;
            alert.plotId = plotId; alert.ruleId = rule.id; alert.activeRuleId = rule.id; alert.ruleName = rule.name;
            alert.metric = rule.metric; alert.operator = rule.operator; alert.observedValue = value;
            alert.threshold = rule.threshold; alert.unit = rule.metric.unit; alert.demoData = data.demoData();
            alert.message = (rule.farmId == null ? "" : farms.findById(rule.farmId).name() + ": ")
                    + rule.name + " — "
                    + (data.demoData() ? "Demonstration observation: " : "Observation: ")
                    + rule.metric.label + " " + value.toPlainString() + " " + rule.metric.unit + " satisfies "
                    + rule.operator.symbol() + " " + rule.threshold.stripTrailingZeros().toPlainString() + " " + rule.metric.unit + ".";
            alert.status = EnvironmentalAlert.Status.ACTIVE; alert.triggeredAt = Instant.now();
            alert.source = rule.metric == AlertRule.Metric.SOIL_PH ? data.soilObservation().source() : data.weatherSnapshot().provider();
            alert.sourceTimestamp = rule.metric == AlertRule.Metric.SOIL_PH ? data.soilObservation().sourceTimestamp() : data.weatherSnapshot().fetchedAt();
            alerts.saveAndFlush(alert);
            Notification notification = new Notification();
            notification.farmId = rule.farmId;
            notification.ownerSub = rule.ownerSub;
            notification.alertId = alert.id; notification.plotId = plotId; notification.title = rule.name;
            notification.message = alert.message; notification.createdAt = alert.triggeredAt; notification.demoData = alert.demoData;
            notifications.save(notification); generated++;
        }
        return new Evaluation(plotId, generated, resolved, skipped, data.demoData());
    }

    public List<EnvironmentalAlert> alerts(UUID plotId, EnvironmentalAlert.Status status) {
        farms.findByPlotId(plotId);
        return mine(alerts.findByPlotIdOrderByTriggeredAtDesc(plotId), alert -> alert.ownerSub).stream()
                .filter(alert -> status == null || alert.status == status).toList();
    }

    public EnvironmentalAlert acknowledge(UUID id) {
        EnvironmentalAlert alert = own(alerts.findById(id), item -> item.ownerSub, "Alert");
        if (alert.status == EnvironmentalAlert.Status.RESOLVED)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A resolved alert cannot be acknowledged");
        if (alert.status == EnvironmentalAlert.Status.ACTIVE) {
            alert.status = EnvironmentalAlert.Status.ACKNOWLEDGED; alert.acknowledgedAt = Instant.now();
        }
        return alerts.save(alert);
    }

    private void resolveRule(UUID ruleId, String reason) { alerts.findByActiveRuleId(ruleId).ifPresent(alert -> resolve(alert, reason)); }
    private void resolve(EnvironmentalAlert alert, String reason) {
        alert.status = EnvironmentalAlert.Status.RESOLVED; alert.resolvedAt = Instant.now();
        alert.resolutionReason = reason; alert.activeRuleId = null; alerts.saveAndFlush(alert);
    }

    public List<Notification> notifications(UUID plotId, boolean unread) {
        if (plotId != null) farms.findByPlotId(plotId);
        List<Notification> result = plotId == null
                ? notifications.findAll(org.springframework.data.domain.Sort.by("createdAt").descending())
                : notifications.findByPlotIdOrderByCreatedAtDesc(plotId);
        return mine(result, item -> item.ownerSub).stream().filter(item -> !unread || !item.read).toList();
    }

    public long unreadCount(UUID plotId) {
        return notifications(plotId, true).size();
    }

    public Notification markRead(UUID id) {
        Notification item = own(notifications.findById(id), found -> found.ownerSub, "Notification");
        if (!item.read) { item.read = true; item.readAt = Instant.now(); }
        return notifications.save(item);
    }

    public void markAllRead(UUID plotId) {
        for (Notification item : notifications(plotId, true)) { item.read = true; item.readAt = Instant.now(); }
    }

    public void deleteNotification(UUID id) {
        notifications.delete(own(notifications.findById(id), item -> item.ownerSub, "Notification"));
    }

    private static <T> List<T> mine(List<T> rows, Function<T, String> owner) {
        String me = CurrentUser.id();
        return rows.stream().filter(row -> me.equals(owner.apply(row))).toList();
    }
    /** Another farmer's row answers 404, so its existence is not revealed. */
    private <T> T own(Optional<T> row, Function<T, String> owner, String type) {
        return row.filter(found -> CurrentUser.id().equals(owner.apply(found))).orElseThrow(() -> missing(type));
    }
    private ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException missing(String type) { return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " not found"); }
}
