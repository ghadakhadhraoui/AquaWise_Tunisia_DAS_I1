package tn.aquawise.environment.alerts;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.environment.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false",
                "spring.datasource.url=jdbc:h2:mem:forecast-alerts;DB_CLOSE_DELAY=-1",
                "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
                "spring.jpa.hibernate.ddl-auto=create-drop"})
class ForecastAlertTest {
    private static final UUID FARM = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1");
    private static final UUID OTHER_FARM = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2");
    private static final LocalDate TODAY = LocalDate.parse("2026-12-24");

    @LocalServerPort int port;
    @Autowired ForecastAlertService service;
    @Autowired ForecastAlertRepository alerts;
    @Autowired NotificationRepository notifications;
    @MockitoBean DailyWeatherService weather;

    @BeforeEach
    void prepare() {
        notifications.deleteAll();
        alerts.deleteAll();
        forecast(new String[]{"18", "19", "36.5", "17", "18", "38", "20"}, new String[]{"0", "0", "0.4", "25", "0", "0", "0"});
    }

    @Test
    void createsReadsUpdatesAndDeletesOverHttp() {
        var client = RestClient.create("http://localhost:" + port + "/api/v1/environment");
        String path = "/farms/" + FARM + "/forecast-alerts";
        var created = client.post().uri(path).body(Map.of("name", "Heat", "type", "HIGH_TEMPERATURE",
                "threshold", 35, "enabled", true)).retrieve().toEntity(ForecastAlert.class);
        assertThat(created.getStatusCode().value()).isEqualTo(201);
        String item = path + "/" + created.getBody().id;
        assertThat(created.getHeaders().getLocation()).hasToString("/api/v1/environment" + item);
        assertThat(client.get().uri(path).retrieve().body(ForecastAlert[].class)).hasSize(1);

        var updated = client.put().uri(item).body(Map.of("name", "Strong heat", "type", "HIGH_TEMPERATURE",
                "threshold", 37, "enabled", true, "version", created.getBody().version)).retrieve().body(ForecastAlert.class);
        assertThat(updated.name).isEqualTo("Strong heat");
        assertThat(client.get().uri(item).retrieve().body(ForecastAlert.class).threshold).isEqualByComparingTo("37");

        assertThat(client.delete().uri(item).retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(204);
        int status = client.get().uri(item).exchange((request, reply) -> reply.getStatusCode().value());
        assertThat(status).isEqualTo(404);
    }

    @Test
    void rejectsInvalidThresholdsOldVersionsAndOtherFarms() {
        assertThatIllegalArgumentException().isThrownBy(() -> create(AlertType.HIGH_TEMPERATURE, "61"));
        assertThatIllegalArgumentException().isThrownBy(() -> create(AlertType.HEAVY_RAINFALL, "0"));
        assertThatIllegalArgumentException().isThrownBy(() -> create(AlertType.PROLONGED_DRY_WEATHER, "2.5"));
        var alert = create(AlertType.HIGH_TEMPERATURE, "35");
        assertThatThrownBy(() -> service.update(FARM, alert.id, request(AlertType.HIGH_TEMPERATURE, "36", true, -1L)))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
        assertThatThrownBy(() -> service.delete(OTHER_FARM, alert.id))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        assertThat(service.list(OTHER_FARM)).isEmpty();
    }

    @Test
    void renamingAnAlertRenamesItsNotificationsEvenOldOnes() {
        var alert = create(AlertType.HIGH_TEMPERATURE, "35");
        service.check(FARM);
        for (String name : new String[] {"Heat in the olives", "Heat again"}) {
            service.update(FARM, alert.id, new ForecastAlertService.AlertRequest(name, AlertType.HIGH_TEMPERATURE, new BigDecimal("35"), true, null));
            var notice = notifications.findAll().get(0);
            assertThat(notice.title).isEqualTo(name);
            notice.forecastAlertId = null; // Like a row saved by the version before
            notifications.save(notice);
        }
        assertThat(service.check(FARM).notificationsCreated()).isZero();
    }

    @Test
    void findsEveryKindOfRiskWithoutNotifyingWhenOnlyReading() {
        var heat = create(AlertType.HIGH_TEMPERATURE, "35");
        var rain = create(AlertType.HEAVY_RAINFALL, "20");
        var dry = create(AlertType.PROLONGED_DRY_WEATHER, "3");
        var longDry = create(AlertType.PROLONGED_DRY_WEATHER, "4");
        var report = service.report(FARM);

        assertThat(result(report, heat).matches()).extracting(AlertEngine.Match::forecastStart)
                .containsExactly(TODAY.plusDays(2), TODAY.plusDays(5));
        assertThat(result(report, rain).matches()).extracting(AlertEngine.Match::forecastStart)
                .containsExactly(TODAY.plusDays(3));
        assertThat(result(report, dry).matches().get(0).forecastEnd()).isEqualTo(TODAY.plusDays(2));
        assertThat(result(report, longDry).status()).isEqualTo(ForecastAlertService.Status.CLEAR);
        assertThat(notifications.count()).isZero();
    }

    @Test
    void notifiesOncePerRiskAndAgainOnlyAfterItHasGone() {
        create(AlertType.HIGH_TEMPERATURE, "35");
        CompletableFuture.allOf(CompletableFuture.runAsync(() -> service.check(FARM)),
                CompletableFuture.runAsync(() -> service.check(FARM))).join();
        assertThat(service.check(FARM).notificationsCreated()).isZero();
        assertThat(notifications.count()).isEqualTo(1);
        var notice = notifications.findAll().get(0);
        assertThat(notice.farmId).isEqualTo(FARM);
        assertThat(notice.message).contains("36.5 °C", "2026-12-26", "Open-Meteo");

        String[] dry = {"0", "0", "0", "0", "0", "0", "0"};
        forecast(new String[]{"18", "18", "18", "18", "18", "18", "18"}, dry);
        service.check(FARM);
        forecast(new String[]{"18", "18", "18", "18", "18", "18", "40"}, dry);
        assertThat(service.check(FARM).notificationsCreated()).isEqualTo(1);
        assertThat(notifications.count()).isEqualTo(2);
    }

    @Test
    void aMissingValueIsUnknownAndNotSafe() {
        var heat = create(AlertType.HIGH_TEMPERATURE, "35");
        service.check(FARM);
        forecast(new String[]{"18", "19", null, "17", "18", "20", "20"}, new String[]{"0", "0", "0", "0", "0", "0", "0"});
        assertThat(result(service.check(FARM), heat).status()).isEqualTo(ForecastAlertService.Status.UNKNOWN);
        assertThat(service.get(FARM, heat.id).notified).isTrue(); // Unknown does not end the known risk.
    }

    @Test
    void aDisabledAlertStaysSilent() {
        var alert = service.create(FARM, request(AlertType.HIGH_TEMPERATURE, "35", false, null));
        assertThat(result(service.check(FARM), alert).status()).isEqualTo(ForecastAlertService.Status.DISABLED);
        assertThat(notifications.count()).isZero();
    }

    @Test
    void keepsAlertsAvailableWhenTheForecastIsNot() {
        create(AlertType.HIGH_TEMPERATURE, "35");
        when(weather.nextDays(any(), any(), anyInt())).thenThrow(new WeatherUnavailableException("down", null));
        assertThatThrownBy(() -> service.check(FARM)).isInstanceOf(WeatherUnavailableException.class);
        assertThat(service.list(FARM)).hasSize(1);
        assertThat(notifications.count()).isZero();
    }

    private ForecastAlert create(AlertType type, String threshold) {
        return service.create(FARM, request(type, threshold, true, null));
    }

    private static ForecastAlertService.AlertRequest request(AlertType type, String threshold, boolean enabled, Long version) {
        return new ForecastAlertService.AlertRequest("Test " + type, type, new BigDecimal(threshold), enabled, version);
    }

    private static ForecastAlertService.Result result(ForecastAlertService.Report report, ForecastAlert alert) {
        return report.results().stream().filter(item -> item.alertId().equals(alert.id)).findFirst().orElseThrow();
    }

    private void forecast(String[] temperatures, String[] rain) {
        List<DailyWeather.Day> days = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            days.add(new DailyWeather.Day(TODAY.plusDays(i), BigDecimal.ONE, decimal(rain[i]), decimal(temperatures[i]), "FORECAST"));
        }
        when(weather.nextDays(any(), any(), anyInt())).thenReturn(new DailyWeather(new BigDecimal("35.6781"),
                new BigDecimal("10.0963"), "Open-Meteo", Instant.parse("2026-12-24T10:00:00Z"), false, false, days));
    }

    private static BigDecimal decimal(String value) { return value == null ? null : new BigDecimal(value); }
}
