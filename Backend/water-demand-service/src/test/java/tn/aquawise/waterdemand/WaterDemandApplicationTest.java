package tn.aquawise.waterdemand;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

@org.springframework.test.context.ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false")
class WaterDemandApplicationTest {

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

    record Health(String status) {}
}
