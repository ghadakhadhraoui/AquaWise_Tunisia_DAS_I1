package tn.aquawise.environment;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "ms2.weather.demo=true",
                "spring.datasource.url=jdbc:h2:mem:daily-weather;DB_CLOSE_DELAY=-1",
                "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
                "spring.jpa.hibernate.ddl-auto=create-drop"})
class DailyWeatherTest {
    private static final String PATH = "/internal/weather/daily";

    @LocalServerPort
    private int port;

    @Test
    void returnsOneLabelledDayForEachRequestedDate() {
        var weather = client().get().uri(PATH + "?lat=35.68&lon=10.1&from=2027-07-05&to=2027-07-11")
                .retrieve().body(DailyWeather.class);

        assertThat(weather).isNotNull();
        assertThat(weather.latitude()).isEqualByComparingTo("35.68");
        assertThat(weather.longitude()).isEqualByComparingTo("10.1");
        assertThat(weather.provider()).isEqualTo("DEMO_DAILY_WEATHER_FIXTURE");
        assertThat(weather.fetchedAt()).isNotNull();
        assertThat(weather.stale()).isFalse();
        assertThat(weather.demoData()).isTrue();
        assertThat(weather.days()).hasSize(7);
        assertThat(weather.days().get(0).date()).isEqualTo(LocalDate.parse("2027-07-05"));
        assertThat(weather.days().get(6).date()).isEqualTo(LocalDate.parse("2027-07-11"));
        assertThat(weather.days()).allSatisfy(day -> {
            assertThat(day.et0Mm()).isPositive();
            assertThat(day.rainMm()).isNotNegative();
            assertThat(day.temperatureC()).isNotNull();
            assertThat(day.dataKind()).isEqualTo("FORECAST");
        });
    }

    @Test
    void acceptsOneDayAndTheLongestRange() {
        assertThat(status("?lat=35.68&lon=10.1&from=2027-07-05&to=2027-07-05")).isEqualTo(200);
        assertThat(status("?lat=35.68&lon=10.1&from=2027-07-01&to=2027-07-31")).isEqualTo(200);
    }

    @Test
    void rejectsInvalidRequests() {
        for (String query : new String[]{
                "?lat=120&lon=10.1&from=2027-07-05&to=2027-07-11",
                "?lat=35.68&lon=181&from=2027-07-05&to=2027-07-11",
                "?lat=35.68&lon=10.1&from=2027-07-11&to=2027-07-05",
                "?lat=35.68&lon=10.1&from=2027-07-01&to=2027-08-01",
                "?lat=35.68&lon=10.1&from=tomorrow&to=2027-07-11",
                "?lat=35.68&lon=10.1&from=2027-07-05"}) {
            assertThat(status(query)).as(query).isEqualTo(400);
        }
    }

    @Test
    void explainsTheErrorInTheSharedFormat() {
        String body = client().get().uri(PATH + "?lat=120&lon=10.1&from=2027-07-05&to=2027-07-11")
                .exchange((request, reply) -> new String(reply.getBody().readAllBytes(), StandardCharsets.UTF_8));
        assertThat(body).contains("INVALID_WEATHER_REQUEST", "Latitude", "missing");
    }

    @Test
    void returnsTheNextSevenDaysForAFarm() {
        var forecast = client().get().uri("/api/v1/environment/farms/aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1/forecast")
                .retrieve().body(DailyWeather.class);
        assertThat(forecast).isNotNull();
        assertThat(forecast.latitude()).isEqualByComparingTo("35.6781");
        assertThat(forecast.demoData()).isTrue();
        assertThat(forecast.days()).hasSize(7);
        assertThat(forecast.days().get(6).date()).isEqualTo(forecast.days().get(0).date().plusDays(6));
    }

    @Test
    void unknownFarmHasNoForecast() {
        int status = client().get().uri("/api/v1/environment/farms/33333333-3333-4333-8333-333333333333/forecast")
                .exchange((request, reply) -> reply.getStatusCode().value());
        assertThat(status).isEqualTo(404);
    }

    private int status(String query) {
        return client().get().uri(PATH + query).exchange((request, reply) -> reply.getStatusCode().value());
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }
}
