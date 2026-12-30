package tn.aquawise.environment.alerts;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.environment.*;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.datasource.url=jdbc:h2:mem:alerts-test;DB_CLOSE_DELAY=-1", "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect", "spring.jpa.hibernate.ddl-auto=create-drop"})
class AlertManagementTest {
    static final UUID PLOT = UUID.fromString("11111111-1111-4111-8111-111111111111");
    static final UUID FARM = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1");
    static final UUID OTHER_FARM = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2");
    @Autowired AlertService service;
    @Autowired AlertRuleRepository rules;
    @Autowired EnvironmentalAlertRepository alerts;
    @Autowired NotificationRepository notifications;
    @MockitoBean EnvironmentService environment;

    @BeforeEach void prepare() {
        notifications.deleteAll(); alerts.deleteAll(); rules.deleteAll();
        when(environment.findByPlotId(PLOT)).thenReturn(new tn.aquawise.environment.TestEnvironment().findByPlotId(PLOT));
        UUID secondPlot = UUID.fromString("22222222-2222-4222-8222-222222222222");
        when(environment.findByPlotId(secondPlot)).thenReturn(new tn.aquawise.environment.TestEnvironment().findByPlotId(secondPlot));
    }
    AlertService.RuleRequest request(String threshold, boolean enabled, Long version) {
        return new AlertService.RuleRequest(PLOT, "Demo ET0 rule", AlertRule.Metric.ET0_MM,
                AlertEngine.Operator.GTE, new BigDecimal(threshold), enabled, version);
    }
    AlertRule create() { return service.create(request("4", true, null)); }

    @Test void crudValidationAndVersionConflict() {
        var rule = create();
        assertThat(service.rule(rule.id).name).isEqualTo("Demo ET0 rule");
        assertThat(service.rules(PLOT)).hasSize(1);
        var updated = service.update(rule.id, request("5", true, rule.version));
        assertThat(updated.threshold).isEqualByComparingTo("5");
        assertThatThrownBy(() -> service.update(rule.id, request("6", true, -1L)))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
        assertThatThrownBy(() -> service.create(request("-1", true, null)))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("400");
        service.delete(rule.id);
        assertThatThrownBy(() -> service.rule(rule.id)).hasMessageContaining("404");
    }

    @Test void renamingAConditionRenamesItsAlertsAndNotifications() {
        var rule = create(); service.evaluatePlot(PLOT);
        service.update(rule.id, new AlertService.RuleRequest(PLOT, "Dry air", AlertRule.Metric.ET0_MM,
                AlertEngine.Operator.GTE, new BigDecimal("4"), true, null));
        var notice = service.notifications(PLOT, false).get(0);
        assertThat(notice.title).isEqualTo("Dry air");
        assertThat(notice.message).contains("Dry air — ").doesNotContain("Demo ET0 rule");
        assertThat(service.alerts(PLOT, null).get(0).ruleName).isEqualTo("Dry air");
        assertThat(notifications.count()).isEqualTo(1);
    }

    @Test void concurrentEvaluationAndAcknowledgementDoNotDuplicate() {
        create();
        CompletableFuture.allOf(CompletableFuture.runAsync(() -> service.evaluatePlot(PLOT)),
                CompletableFuture.runAsync(() -> service.evaluatePlot(PLOT))).join();
        assertThat(alerts.count()).isEqualTo(1); assertThat(notifications.count()).isEqualTo(1);
        var alert = service.alerts(PLOT, null).get(0);
        service.acknowledge(alert.id); service.acknowledge(alert.id); service.evaluatePlot(PLOT);
        assertThat(service.alerts(PLOT, null).get(0).status).isEqualTo(EnvironmentalAlert.Status.ACKNOWLEDGED);
        assertThat(notifications.count()).isEqualTo(1);
        assertThat(alert.source).isEqualTo("DEMO_WEATHER_FIXTURE"); assertThat(alert.sourceTimestamp).isNotNull();
    }

    void observation(BigDecimal value) {
        var fixture = new tn.aquawise.environment.TestEnvironment().findByPlotId(PLOT);
        when(environment.findByPlotId(PLOT)).thenReturn(new EnvironmentService.EnvironmentResponse(PLOT,
                true, fixture.notice(), new WeatherSnapshot(PLOT, fixture.weatherSnapshot().fetchedAt(), value,
                "TEST_WEATHER_FIXTURE"), fixture.climateSummary(), fixture.soilObservation()));
    }

    @Test void missingIsNotZeroAndNormalConditionsResolveWithHistory() {
        create(); observation(null);
        assertThat(service.evaluatePlot(PLOT).skippedMissing()).isEqualTo(1); assertThat(alerts.count()).isZero();
        observation(new BigDecimal("4.2")); service.evaluatePlot(PLOT);
        observation(null); service.evaluatePlot(PLOT);
        assertThat(service.alerts(PLOT, EnvironmentalAlert.Status.ACTIVE)).hasSize(1);
        observation(new BigDecimal("3")); assertThat(service.evaluatePlot(PLOT).resolved()).isEqualTo(1);
        assertThat(service.alerts(PLOT, null).get(0).resolvedAt).isNotNull();
        observation(new BigDecimal("4.2")); service.evaluatePlot(PLOT);
        assertThat(alerts.count()).isEqualTo(2); assertThat(notifications.count()).isEqualTo(2);
    }

    @Test void notificationsAndRuleDeletionPreserveHistory() {
        var rule = create(); service.evaluatePlot(PLOT);
        var notification = service.notifications(PLOT, true).get(0);
        assertThat(service.unreadCount(PLOT)).isEqualTo(1);
        assertThat(service.markRead(notification.id).readAt).isNotNull();
        service.markRead(notification.id); assertThat(service.unreadCount(PLOT)).isZero();
        service.markAllRead(PLOT);
        service.delete(rule.id);
        assertThat(service.alerts(PLOT, null).get(0).resolutionReason).isEqualTo("Rule deleted");
        assertThat(notifications.count()).isEqualTo(1);
        service.deleteNotification(notification.id); assertThat(notifications.count()).isZero();
        assertThat(alerts.count()).isEqualTo(1);
    }

    @Test void disabledRulesAndDeletedNotificationsDoNotGenerateAgain() {
        var rule = create(); service.evaluatePlot(PLOT);
        service.deleteNotification(service.notifications(PLOT, false).get(0).id);
        service.evaluatePlot(PLOT); assertThat(notifications.count()).isZero();
        service.update(rule.id, request("4", false, rule.version));
        service.evaluatePlot(PLOT);
        assertThat(service.alerts(PLOT, EnvironmentalAlert.Status.ACTIVE)).isEmpty();
        assertThat(alerts.count()).isEqualTo(1);
    }

    @Test void soilMetricAndOperatorsCompareDecimalValues() {
        service.create(new AlertService.RuleRequest(PLOT, "Demo pH", AlertRule.Metric.SOIL_PH,
                AlertEngine.Operator.GT, new BigDecimal("7"), true, null));
        assertThat(service.evaluatePlot(PLOT).generated()).isEqualTo(1);
        assertThat(service.alerts(PLOT, null).get(0).source).isEqualTo("DEMO_DATASET_FIXTURE");
        assertThat(AlertEngine.compare(new BigDecimal("4.20"), new BigDecimal("4.2"), AlertEngine.Operator.EQ)).isTrue();
        assertThat(AlertEngine.compare(BigDecimal.ONE, BigDecimal.TEN, AlertEngine.Operator.LT)).isTrue();
        assertThat(AlertEngine.compare(BigDecimal.ONE, BigDecimal.ONE, AlertEngine.Operator.LTE)).isTrue();
        assertThatThrownBy(() -> AlertEngine.compare(null, BigDecimal.ONE, AlertEngine.Operator.LT)).isInstanceOf(NullPointerException.class);
    }

    AlertService.ConditionRequest weatherCondition(AlertRule.Metric metric, AlertEngine.Operator operator, String threshold, boolean enabled) {
        return new AlertService.ConditionRequest("Demo weather condition", metric, operator, new BigDecimal(threshold), enabled, null);
    }

    @Test void farmConditionsAreIsolatedAndKeepHistoryAndNotificationReadState() {
        var condition = service.createCondition(FARM, weatherCondition(AlertRule.Metric.TEMPERATURE_C, AlertEngine.Operator.GT, "35", true));
        assertThat(condition.farmId).isEqualTo(FARM);
        assertThat(service.conditions(FARM)).hasSize(1); assertThat(service.conditions(OTHER_FARM)).isEmpty();
        assertThatThrownBy(() -> service.condition(OTHER_FARM, condition.id)).hasMessageContaining("404");
        assertThat(service.evaluateFarm(FARM).generated()).isEqualTo(1);
        assertThat(service.evaluateFarm(FARM).generated()).isZero();
        assertThat(service.farmAlerts(OTHER_FARM)).isEmpty(); assertThat(service.farmNotifications(OTHER_FARM, false)).isEmpty();
        var notification = service.farmNotifications(FARM, true).get(0);
        assertThat(notification.message).contains("Olive Grove", "36.5", "35", "Demonstration");
        assertThat(notification.farmId).isEqualTo(FARM);
        service.markRead(notification.id); assertThat(service.farmUnreadCount(FARM)).isZero();
        service.deleteCondition(FARM, condition.id);
        assertThat(service.farmAlerts(FARM).get(0).status).isEqualTo(EnvironmentalAlert.Status.RESOLVED);
        assertThat(service.farmNotifications(FARM, false)).hasSize(1);
    }

    @Test void supportedWeatherMetricsUseTheirOwnObservationsAndUnits() {
        var metrics = new AlertRule.Metric[] { AlertRule.Metric.TEMPERATURE_C, AlertRule.Metric.DAILY_MAX_TEMPERATURE_C,
                AlertRule.Metric.DAILY_RAIN_MM, AlertRule.Metric.WIND_SPEED_KMH, AlertRule.Metric.HUMIDITY_PERCENT };
        String[] thresholds = {"35", "37", "20", "50", "30"};
        for (int i = 0; i < metrics.length; i++) service.createCondition(FARM, weatherCondition(metrics[i],
                i == 4 ? AlertEngine.Operator.LT : AlertEngine.Operator.GT, thresholds[i], true));
        assertThat(service.evaluateFarm(FARM).generated()).isEqualTo(5);
        assertThat(service.farmAlerts(FARM)).allMatch(alert -> alert.demoData && alert.sourceTimestamp != null);
        assertThat(service.evaluateFarm(FARM).generated()).isZero();
        assertThat(service.farmNotifications(FARM, false)).hasSize(5);
    }

    @Test void disabledAndMissingTemperatureDoNotTriggerAndNormalWeatherResolves() {
        var condition = service.createCondition(FARM, weatherCondition(AlertRule.Metric.TEMPERATURE_C, AlertEngine.Operator.GT, "35", false));
        assertThat(service.evaluateFarm(FARM).generated()).isZero();
        service.updateCondition(FARM, condition.id, weatherCondition(AlertRule.Metric.TEMPERATURE_C, AlertEngine.Operator.GT, "35", true));
        observation(new BigDecimal("4.2")); // Four-argument fixture has no temperature.
        assertThat(service.evaluateFarm(FARM).skippedMissing()).isEqualTo(1);
        assertThat(service.farmNotifications(FARM, false)).isEmpty();
        var fixture = new tn.aquawise.environment.TestEnvironment().findByPlotId(PLOT);
        when(environment.findByPlotId(PLOT)).thenReturn(fixture);
        assertThat(service.evaluateFarm(FARM).generated()).isEqualTo(1);
        var weather = fixture.weatherSnapshot();
        when(environment.findByPlotId(PLOT)).thenReturn(new EnvironmentService.EnvironmentResponse(PLOT, true, fixture.notice(),
                new WeatherSnapshot(PLOT, weather.fetchedAt(), weather.et0Mm(), weather.provider(), new BigDecimal("30"),
                        weather.dailyMaximumTemperatureC(), weather.dailyRainMm(), weather.windSpeedKmh(), weather.humidityPercent(), weather.weatherDate()),
                fixture.climateSummary(), fixture.soilObservation()));
        assertThat(service.evaluateFarm(FARM).resolved()).isEqualTo(1);
        assertThat(service.farmAlerts(FARM).get(0).resolutionReason).isEqualTo("Condition returned to normal");
    }

    @Test void weatherThresholdValidationRejectsInvalidRangesAndNonWeatherMetrics() {
        assertThatThrownBy(() -> service.createCondition(FARM, weatherCondition(AlertRule.Metric.TEMPERATURE_C, AlertEngine.Operator.GT, "61", true))).hasMessageContaining("400");
        assertThatThrownBy(() -> service.createCondition(FARM, weatherCondition(AlertRule.Metric.HUMIDITY_PERCENT, AlertEngine.Operator.LT, "101", true))).hasMessageContaining("400");
        assertThatThrownBy(() -> service.createCondition(FARM, weatherCondition(AlertRule.Metric.DAILY_RAIN_MM, AlertEngine.Operator.GT, "-1", true))).hasMessageContaining("400");
        assertThatThrownBy(() -> service.createCondition(FARM, weatherCondition(AlertRule.Metric.SOIL_PH, AlertEngine.Operator.GT, "7", true))).hasMessageContaining("400");
        assertThatThrownBy(() -> service.createCondition(FARM, weatherCondition(AlertRule.Metric.TEMPERATURE_C, AlertEngine.Operator.EQ, "35", true))).hasMessageContaining("400");
        var frost = service.createCondition(FARM, weatherCondition(AlertRule.Metric.TEMPERATURE_C, AlertEngine.Operator.LT, "-3", true));
        assertThat(frost.threshold).isEqualByComparingTo("-3");
        assertThat(service.evaluateFarm(FARM).generated()).isZero();
    }
}
