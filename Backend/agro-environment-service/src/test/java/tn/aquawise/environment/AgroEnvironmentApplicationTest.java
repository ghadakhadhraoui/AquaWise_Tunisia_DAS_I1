package tn.aquawise.environment;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "spring.datasource.url=jdbc:h2:mem:environment-health;DB_CLOSE_DELAY=-1", "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect", "spring.jpa.hibernate.ddl-auto=create-drop"})
class AgroEnvironmentApplicationTest {

    @LocalServerPort
    private int port;

    @Test
    void healthIsUp() {
        Health health = RestClient.create().get()
                .uri("http://localhost:" + port + "/actuator/health")
                .retrieve()
                .body(Health.class);

        assertThat(health).isEqualTo(new Health("UP"));
    }

    @Test
    void returnsLabelledEnvironmentalComponentsForBothDemonstrationPlots() {
        String[][] fixtures = {
                {"11111111-1111-4111-8111-111111111111", "4.2", "35.0", "7.2", "MEDIUM", "2026-11-30T09:00:00Z"},
                {"22222222-2222-4222-8222-222222222222", "3.1", "48.0", "6.8", "LIGHT", "2026-11-30T10:00:00Z"}
        };
        for (String[] fixture : fixtures) {
            var response = RestClient.create().get()
                    .uri("http://localhost:" + port + "/api/v1/environment/plots/" + fixture[0])
                    .retrieve().toEntity(EnvironmentService.EnvironmentResponse.class);
            assertThat(response.getStatusCode().value()).isEqualTo(200);
            var environment = response.getBody();
            assertThat(environment).isNotNull();
            UUID plotId = UUID.fromString(fixture[0]);
            assertThat(environment.plotId()).isEqualTo(plotId);
            assertThat(environment.demoData()).isTrue();
            assertThat(environment.notice()).contains("Synthetic", "not measurements");
            assertThat(environment.weatherSnapshot().plotId()).isEqualTo(plotId);
            assertThat(environment.weatherSnapshot().et0Mm()).isEqualByComparingTo(fixture[1]);
            assertThat(environment.weatherSnapshot().provider()).isEqualTo("DEMO_WEATHER_FIXTURE");
            assertThat(environment.weatherSnapshot().fetchedAt()).isEqualTo(Instant.parse(fixture[5]));
            assertThat(environment.climateSummary().plotId()).isEqualTo(plotId);
            assertThat(environment.climateSummary().month()).isEqualTo(11);
            assertThat(environment.climateSummary().rainMm()).isEqualByComparingTo(fixture[2]);
            assertThat(environment.climateSummary().source()).isEqualTo("DEMO_CLIMATE_FIXTURE");
            assertThat(environment.climateSummary().sourceTimestamp()).isNotNull();
            assertThat(environment.soilObservation().plotId()).isEqualTo(plotId);
            assertThat(environment.soilObservation().pH()).isEqualByComparingTo(fixture[3]);
            assertThat(environment.soilObservation().texture()).isEqualTo(fixture[4]);
            assertThat(environment.soilObservation().source()).isEqualTo("DEMO_DATASET_FIXTURE");
            assertThat(environment.soilObservation().sourceTimestamp()).isNotNull();
        }
    }

    @Test
    void unknownPlotReturns404WithoutEnvironmentalValues() {
        ResponseEntity<String> response = RestClient.create().get()
                .uri("http://localhost:" + port + "/api/v1/environment/plots/33333333-3333-4333-8333-333333333333")
                .exchange((request, reply) -> ResponseEntity.status(reply.getStatusCode())
                        .body(new String(reply.getBody().readAllBytes(), StandardCharsets.UTF_8)));
        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody()).doesNotContain("weatherSnapshot", "climateSummary", "soilObservation", "et0Mm");
    }

    record Health(String status) {}

    @Test
    void farmWeatherConditionHttpCrudAndPureWeatherRetrieval() {
        var client = RestClient.create("http://localhost:" + port + "/api/v1/environment");
        var farms = client.get().uri("/farms").retrieve().body(DemoFarmService.FarmReference[].class);
        assertThat(farms).hasSize(2);
        assertThat(farms[0].demoData()).isTrue(); assertThat(farms[0].latitude()).isNotNull();
        String path = "/farms/" + farms[0].id() + "/conditions";
        var body = java.util.Map.of("name", "HTTP farm temperature", "metric", "TEMPERATURE_C", "operator", "GT", "threshold", 35, "enabled", true);
        var created = client.post().uri(path).body(body).retrieve().toEntity(tn.aquawise.environment.alerts.AlertRule.class);
        assertThat(created.getStatusCode().value()).isEqualTo(201);
        assertThat(created.getBody().farmId).isEqualTo(farms[0].id());
        String item = path + "/" + created.getBody().id;
        assertThat(client.get().uri(item).retrieve().body(tn.aquawise.environment.alerts.AlertRule.class).name).isEqualTo("HTTP farm temperature");
        client.get().uri("/farms/" + farms[0].id() + "/weather").retrieve().toBodilessEntity();
        var before = client.get().uri("/farms/" + farms[0].id() + "/alerts").retrieve().body(String.class);
        assertThat(before).isEqualTo("[]"); // Reading weather must not evaluate conditions.
        var updated = client.put().uri(item).body(java.util.Map.of("name", "Updated condition", "metric", "TEMPERATURE_C", "operator", "GTE", "threshold", 36, "enabled", true))
                .retrieve().body(tn.aquawise.environment.alerts.AlertRule.class);
        assertThat(updated.name).isEqualTo("Updated condition");
        client.post().uri("/farms/" + farms[0].id() + "/evaluate").retrieve().toBodilessEntity();
        client.delete().uri(item).retrieve().toBodilessEntity();
        int deletedStatus = client.get().uri(item).exchange((req, response) -> response.getStatusCode().value());
        assertThat(deletedStatus).isEqualTo(404);
    }

    @Test
    void alertApiValidatesBodiesAndPreservesHistoryAfterRuleDeletion() {
        var client = RestClient.create("http://localhost:" + port + "/api/v1/environment");
        var request = new tn.aquawise.environment.alerts.AlertService.RuleRequest(
                UUID.fromString("11111111-1111-4111-8111-111111111111"), "HTTP test rule",
                tn.aquawise.environment.alerts.AlertRule.Metric.ET0_MM,
                tn.aquawise.environment.alerts.AlertEngine.Operator.GTE, new java.math.BigDecimal("4"), true, null);
        var created = client.post().uri("/alert-rules").body(request).retrieve()
                .toEntity(tn.aquawise.environment.alerts.AlertRule.class);
        assertThat(created.getStatusCode().value()).isEqualTo(201);
        assertThat(created.getHeaders().getLocation()).hasToString("/api/v1/environment/alert-rules/" + created.getBody().id);
        var id = created.getBody().id;
        client.post().uri("/plots/" + request.plotId() + "/evaluate").retrieve().toBodilessEntity();
        var generated = client.get().uri("/plots/" + request.plotId() + "/alerts").retrieve()
                .body(tn.aquawise.environment.alerts.EnvironmentalAlert[].class);
        assertThat(generated).anyMatch(alert -> alert.ruleId.equals(id));
        client.delete().uri("/alert-rules/" + id).retrieve().toBodilessEntity();
        var history = client.get().uri("/plots/" + request.plotId() + "/alerts").retrieve()
                .body(tn.aquawise.environment.alerts.EnvironmentalAlert[].class);
        assertThat(history).anyMatch(alert -> alert.ruleId.equals(id)
                && alert.status == tn.aquawise.environment.alerts.EnvironmentalAlert.Status.RESOLVED);
        int invalidStatus = client.post().uri("/alert-rules").body(java.util.Map.of("name", ""))
                .exchange((req, response) -> response.getStatusCode().value());
        assertThat(invalidStatus).isEqualTo(400);
    }
}
