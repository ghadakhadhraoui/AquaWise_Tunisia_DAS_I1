package tn.aquawise.environment;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Uses a fake Open-Meteo server, so the tests need no internet. Port 1 stands for a provider that is down. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "ms2.weather.demo=false",
                "ms2.weather.open-meteo-url=http://127.0.0.1:1",
                "spring.datasource.url=jdbc:h2:mem:real-weather;DB_CLOSE_DELAY=-1",
                "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
                "spring.jpa.hibernate.ddl-auto=create-drop"})
class RealWeatherTest {
    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final LocalDate TODAY = LocalDate.parse("2026-12-24");
    private static final BigDecimal LAT = new BigDecimal("35.68");
    private static final BigDecimal LON = new BigDecimal("10.1");
    private static final String REPLY = """
            {"latitude":35.6875,"longitude":10.125,"timezone":"Africa/Tunis","daily":{
              "time":["2026-12-24","2026-12-25"],
              "temperature_2m_max":[17.4,16.2],
              "precipitation_sum":[0.0,3.1],
              "et0_fao_evapotranspiration":[1.9,null]}}
            """;

    @LocalServerPort
    private int port;
    private HttpServer openMeteo;
    private volatile int status = 200;
    private volatile String reply = REPLY;
    private volatile String query;

    @BeforeEach
    void startFakeProvider() throws Exception {
        openMeteo = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        openMeteo.createContext("/v1/forecast", exchange -> {
            query = exchange.getRequestURI().getQuery();
            byte[] body = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        openMeteo.start();
    }

    @AfterEach
    void stopFakeProvider() {
        openMeteo.stop(0);
    }

    @Test
    void returnsProviderValuesAndKeepsAMissingValueNull() {
        var weather = service(new MovableClock()).find(LAT, LON, TODAY, TODAY.plusDays(1));

        assertThat(query).contains("latitude=35.68", "longitude=10.1", "timezone=Africa/Tunis",
                "start_date=2026-12-24", "end_date=2026-12-25", "et0_fao_evapotranspiration");
        assertThat(weather.provider()).isEqualTo("Open-Meteo");
        assertThat(weather.demoData()).isFalse();
        assertThat(weather.stale()).isFalse();
        assertThat(weather.fetchedAt()).isEqualTo(NOW);
        assertThat(weather.latitude()).isEqualByComparingTo(LAT); // Not the provider's grid point.
        assertThat(weather.longitude()).isEqualByComparingTo(LON);
        assertThat(weather.days()).hasSize(2);
        assertThat(weather.days().get(0).temperatureC()).isEqualByComparingTo("17.4");
        assertThat(weather.days().get(0).et0Mm()).isEqualByComparingTo("1.9");
        assertThat(weather.days().get(1).rainMm()).isEqualByComparingTo("3.1");
        assertThat(weather.days().get(1).et0Mm()).isNull();
    }

    @Test
    void servesASavedAnswerForLessThan24HoursWhenTheProviderFails() {
        var clock = new MovableClock();
        var service = service(clock);
        LocalDate tomorrow = TODAY.plusDays(1);
        service.find(LAT, LON, tomorrow, tomorrow);
        status = 500;

        clock.now = NOW.plusSeconds(3 * 3600);
        var saved = service.find(LAT, LON, tomorrow, tomorrow);
        assertThat(saved.stale()).isTrue();
        assertThat(saved.fetchedAt()).isEqualTo(NOW);

        clock.now = NOW.plusSeconds(24 * 3600);
        assertThatThrownBy(() -> service.find(LAT, LON, tomorrow, tomorrow))
                .isInstanceOf(WeatherUnavailableException.class);
    }

    @Test
    void rejectsAnUnusableProviderAnswer() {
        for (String broken : new String[]{"{}", "{"}) {
            reply = broken;
            assertThatThrownBy(() -> service(new MovableClock()).find(LAT, LON, TODAY, TODAY))
                    .as(broken).isInstanceOf(WeatherUnavailableException.class);
        }
    }

    @Test
    void rejectsDatesOutsideTheForecast() {
        var service = service(new MovableClock());
        assertThat(service.find(LAT, LON, TODAY, TODAY.plusDays(15)).days()).hasSize(16);
        assertThatThrownBy(() -> service.find(LAT, LON, TODAY.minusDays(1), TODAY))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("2027-01-08");
        assertThatThrownBy(() -> service.find(LAT, LON, TODAY, TODAY.plusDays(16)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void returns503WhenTheProviderIsDown() {
        LocalDate day = LocalDate.now(ZoneId.of("Africa/Tunis")).plusDays(1);
        String answer = RestClient.create("http://localhost:" + port).get()
                .uri("/internal/weather/daily?lat=35.68&lon=10.1&from=" + day + "&to=" + day)
                .exchange((request, response) -> response.getStatusCode().value() + " "
                        + new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8));
        assertThat(answer).startsWith("503").contains("WEATHER_UNAVAILABLE");
    }

    private DailyWeatherService service(Clock clock) {
        String url = "http://127.0.0.1:" + openMeteo.getAddress().getPort();
        return new DailyWeatherService(new OpenMeteoClient(url), false, clock);
    }

    private static final class MovableClock extends Clock {
        private Instant now = NOW;

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        @Override public Instant instant() { return now; }
    }
}
