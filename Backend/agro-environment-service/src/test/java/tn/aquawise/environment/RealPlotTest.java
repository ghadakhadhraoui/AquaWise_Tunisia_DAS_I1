package tn.aquawise.environment;

import com.sun.net.httpserver.HttpServer;
import feign.FeignException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.environment.alerts.*;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** MS1 plots, owners, saved forecasts and past climate, with a fake Open-Meteo and a fake MS1. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.datasource.url=jdbc:h2:mem:real-plots;DB_CLOSE_DELAY=-1",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect", "spring.jpa.hibernate.ddl-auto=create-drop"})
class RealPlotTest {
    private static final UUID PLOT = UUID.fromString("c41d0000-0000-4000-8000-000000000007");
    private static final UUID FARM = UUID.fromString("9e2b0000-0000-4000-8000-000000000003");
    private static final UUID DEMO_FARM = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1");
    private static final BigDecimal LAT = new BigDecimal("35.678123"), LON = new BigDecimal("10.096345");
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Africa/Tunis"));
    private static HttpServer openMeteo;
    private static volatile boolean down;
    private static volatile int archiveCalls;

    @DynamicPropertySource
    static void provider(DynamicPropertyRegistry properties) throws Exception {
        openMeteo = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        openMeteo.createContext("/", exchange -> {
            Map<String, String> query = Arrays.stream(exchange.getRequestURI().getQuery().split("&"))
                    .map(item -> item.split("=", 2)).collect(Collectors.toMap(item -> item[0], item -> item[1]));
            byte[] body = answer(exchange.getRequestURI().getPath(), query).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(down ? 503 : 200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        openMeteo.start();
        String url = "http://127.0.0.1:" + openMeteo.getAddress().getPort();
        properties.add("ms2.weather.open-meteo-url", () -> url);
        properties.add("ms2.climate.archive-url", () -> url);
        properties.add("ms2.soil.url", () -> "http://127.0.0.1:1"); // The soil map is stopped: see SoilGridsTest
    }

    /** Every day: 36 C, no rain, ET0 5 mm. In the archive, July of year Y has 5 mm plus 0.1 mm per year since the first. */
    private static String answer(String path, Map<String, String> query) {
        boolean archive = path.equals("/v1/archive");
        if (archive) archiveCalls++;
        LocalDate from = LocalDate.parse(query.getOrDefault("start_date", TODAY.toString()));
        LocalDate to = LocalDate.parse(query.getOrDefault("end_date", from.toString()));
        List<LocalDate> days = from.datesUntil(to.plusDays(1)).toList();
        String et0 = days.stream().map(day -> archive ? String.valueOf(5 + (day.getYear() - from.getYear()) / 10.0) : "5")
                .collect(Collectors.joining(","));
        String temperature = days.stream().map(day -> "36").collect(Collectors.joining(","));
        return "{\"current\":{\"temperature_2m\":34.5,\"relative_humidity_2m\":30,\"wind_speed_10m\":12},\"daily\":{\"time\":["
                + days.stream().map(day -> "\"" + day + "\"").collect(Collectors.joining(",")) + "],"
                + "\"temperature_2m_" + (archive ? "mean" : "max") + "\":[" + temperature + "],"
                + "\"precipitation_sum\":[" + days.stream().map(day -> "0").collect(Collectors.joining(",")) + "],"
                + "\"et0_fao_evapotranspiration\":[" + et0 + "]}}";
    }

    @AfterAll static void stop() { openMeteo.stop(0); }

    @MockitoBean FarmPlotClient ms1;
    @Autowired FarmDirectory farms;
    @Autowired PlotEnvironment environment;
    @Autowired AlertService conditions;
    @Autowired ForecastAlertService forecasts;
    @Autowired DailyWeatherService weather;
    @Autowired WeatherSnapshotRepository snapshots;
    @Autowired ClimateService climate;
    @Autowired PlotReferenceRepository references;
    @Autowired OwnerBackfill backfill;
    @Autowired AlertRuleRepository rules;

    @BeforeEach
    void ahmedOwnsThePlot() {
        down = false;
        when(ms1.farms(anyString())).thenReturn(List.of());
        var plot = new FarmPlotClient.Plot(PLOT, FARM, "Plot A", LAT, LON, false);
        when(ms1.farms("Bearer ahmed")).thenReturn(List.of(new FarmPlotClient.Farm(FARM, "Ferme Ahmed")));
        when(ms1.plots(FARM, "Bearer ahmed")).thenReturn(List.of(plot));
        when(ms1.plot(PLOT, "Bearer ahmed")).thenReturn(plot);
        var forbidden = mock(FeignException.class);
        when(forbidden.status()).thenReturn(403);
        when(ms1.plot(PLOT, "Bearer salma")).thenThrow(forbidden);
        login("ahmed");
    }

    @AfterEach void logout() { SecurityContextHolder.clearContext(); }

    private static void login(String user) {
        var jwt = Jwt.withTokenValue(user).header("alg", "none").subject(user).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    }

    @Test
    void listsTheFarmersPlotsNextToTheDemonstrationFarms() {
        assertThat(farms.findAll()).extracting(FarmDirectory.FarmReference::id).hasSize(3).contains(PLOT, DEMO_FARM);
        login("salma");
        assertThat(farms.findAll()).hasSize(2).allMatch(FarmDirectory.FarmReference::demoData);
        assertThatThrownBy(() -> environment.find(PLOT)).isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
    }

    @Test
    void showsRealWeatherAndUnknownSoilForAnMs1Plot() {
        var found = environment.find(PLOT);
        assertThat(found.demoData()).isFalse();
        assertThat(found.weatherSnapshot().temperatureC()).isEqualByComparingTo("34.5");
        assertThat(found.weatherSnapshot().et0Mm()).isEqualByComparingTo("5");
        assertThat(found.weatherSnapshot().provider()).isEqualTo("Open-Meteo");
        assertThat(found.soilObservation().pH()).isNull();
        assertThat(found.soilObservation().texture()).isNull();
        assertThat(found.soilObservation().dataKind()).isEqualTo("UNKNOWN");
        assertThat(found.climateSummary().source()).startsWith("Open-Meteo archive");
    }

    @Test
    void twoFirstRequestsTogetherBothGetTheirAnswer() {
        references.deleteAll();
        Runnable request = () -> { login("ahmed"); farms.findByPlotId(PLOT); SecurityContextHolder.clearContext(); };
        java.util.stream.IntStream.range(0, 8).mapToObj(i -> java.util.concurrent.CompletableFuture.runAsync(request)).toList()
                .forEach(java.util.concurrent.CompletableFuture::join);
        assertThat(references.count()).isEqualTo(1);
    }

    @Test
    void ms1DownBlocksTheRealPlotButNotTheDemonstration() {
        var broken = mock(FeignException.class);
        when(broken.status()).thenReturn(500);
        when(ms1.farms("Bearer ahmed")).thenThrow(broken);
        when(ms1.plot(PLOT, "Bearer ahmed")).thenThrow(broken);
        assertThat(farms.findAll()).hasSize(2);
        assertThatThrownBy(() -> environment.find(PLOT)).hasMessageContaining("503");
        assertThat(environment.find(UUID.fromString("11111111-1111-4111-8111-111111111111")).demoData()).isTrue();
    }

    @Test
    void oneFarmerNeverSeesOrDeletesTheAlertsOfAnother() {
        var hot = new AlertService.ConditionRequest("Hot", AlertRule.Metric.TEMPERATURE_C, AlertEngine.Operator.GTE, new BigDecimal("30"), true, null);
        var mine = conditions.createCondition(DEMO_FARM, hot);
        conditions.evaluateFarm(DEMO_FARM);
        var alert = forecasts.create(DEMO_FARM, new ForecastAlertService.AlertRequest("Heat", AlertType.HIGH_TEMPERATURE, new BigDecimal("35"), true, null));
        forecasts.check(DEMO_FARM);
        var notice = conditions.farmNotifications(DEMO_FARM, false);
        assertThat(notice).hasSize(2);

        login("salma");
        assertThat(conditions.conditions(DEMO_FARM)).isEmpty();
        assertThat(conditions.rules(null)).isEmpty();
        assertThat(conditions.farmAlerts(DEMO_FARM)).isEmpty();
        assertThat(conditions.farmNotifications(DEMO_FARM, false)).isEmpty();
        assertThat(conditions.unreadCount(null)).isZero();
        assertThat(forecasts.list(DEMO_FARM)).isEmpty();
        assertThatThrownBy(() -> conditions.deleteCondition(DEMO_FARM, mine.id)).hasMessageContaining("404");
        assertThatThrownBy(() -> conditions.updateCondition(DEMO_FARM, mine.id, hot)).hasMessageContaining("404");
        assertThatThrownBy(() -> conditions.markRead(notice.get(0).id)).hasMessageContaining("404");
        assertThatThrownBy(() -> conditions.deleteNotification(notice.get(0).id)).hasMessageContaining("404");
        assertThatThrownBy(() -> forecasts.delete(DEMO_FARM, alert.id)).hasMessageContaining("404");
        conditions.evaluateFarm(DEMO_FARM);

        login("ahmed");
        assertThat(conditions.farmNotifications(DEMO_FARM, true)).hasSize(2);
        conditions.deleteCondition(DEMO_FARM, mine.id);
        forecasts.delete(DEMO_FARM, alert.id);
    }

    @Test
    void theHourlyCheckRevalidatesThePlotWithoutSavingFarmerTokens() throws Exception {
        var alert  = forecasts.create(PLOT, new ForecastAlertService.AlertRequest("Dry week", AlertType.PROLONGED_DRY_WEATHER, new BigDecimal("3"), true, null));
        SecurityContextHolder.clearContext();
        var file = java.nio.file.Files.createTempFile("monitor", ".key");
        try {
            java.nio.file.Files.writeString(file, "test");
            System.setProperty("monitoring.key.path", file.toString());
            when(ms1.monitor(PLOT,"test","ahmed")).thenReturn(new FarmPlotClient.Plot(PLOT,FARM,"Plot A",LAT,LON,true));
            forecasts.checkAllFarms();
            login("ahmed");
            assertThat(conditions.farmNotifications(PLOT,true)).isEmpty();
            SecurityContextHolder.clearContext();
            when(ms1.monitor(PLOT,"test","ahmed")).thenReturn(new FarmPlotClient.Plot(PLOT,FARM,"Plot A",LAT,LON,false));
            forecasts.checkAllFarms();
        } finally {
            System.clearProperty("monitoring.key.path");
            java.nio.file.Files.deleteIfExists(file);
        }
        login("ahmed");
        assertThat(conditions.farmNotifications(PLOT, true)).singleElement()
                .satisfies(item -> assertThat(item.message).contains("Plot A", "Open-Meteo"));
        forecasts.delete(PLOT, alert.id);
    }

    @Test
    void aSavedForecastIsReadFromTheDatabaseWhenTheProviderIsDown() {
        weather.find(LAT, LON, TODAY, TODAY.plusDays(6));
        assertThat(snapshots.count()).isGreaterThanOrEqualTo(7);
        down = true;
        var saved = weather.find(LAT, LON, TODAY.plusDays(2), TODAY.plusDays(4)); // A shorter period of the same place.
        assertThat(saved.stale()).isTrue();
        assertThat(saved.latitude()).isEqualByComparingTo(LAT);
        assertThat(saved.days()).hasSize(3).allSatisfy(day -> assertThat(day.et0Mm()).isEqualByComparingTo("5"));
        assertThatThrownBy(() -> weather.find(LAT, LON, TODAY, TODAY.plusDays(9))).isInstanceOf(WeatherUnavailableException.class);
    }

    @Test
    void pastDaysAreEstimatedAndNeverMixedWithAForecast() {
        var past = weather.find(LAT, LON, TODAY.minusDays(3), TODAY.minusDays(1));
        assertThat(past.days()).hasSize(3).allMatch(day -> day.dataKind().equals("ESTIMATED"));
        assertThatThrownBy(() -> weather.find(LAT, LON, TODAY.minusDays(1), TODAY)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> weather.find(LAT, LON, TODAY.minusDays(200), TODAY.minusDays(199))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void climateGivesLowTypicalAndHighMonthsAndAsksTheArchiveOnce() {
        BigDecimal latitude = new BigDecimal("36.80"), longitude = new BigDecimal("10.18");
        int before = archiveCalls;
        var july = climate.historical(latitude, longitude, 7, 7);
        // July totals: 31 x 5.0, 31 x 5.1 ... 31 x 5.9
        assertThat(july.months()).singleElement().satisfies(month -> {
            assertThat(month.et0LowMm()).isEqualByComparingTo("158.1");
            assertThat(month.et0TypicalMm()).isEqualByComparingTo("168.95");
            assertThat(month.et0HighMm()).isEqualByComparingTo("179.8");
            assertThat(month.temperatureTypicalC()).isEqualByComparingTo("36");
        });
        assertThat(july.dataKind()).isEqualTo("SCENARIO");
        assertThat(july.toYear() - july.fromYear()).isEqualTo(9);
        down = true;
        assertThat(climate.historical(latitude, longitude, 11, 2).months()).extracting(ClimateService.Month::month).containsExactly(1, 2, 11, 12);
        assertThat(archiveCalls - before).isEqualTo(1);
        assertThatThrownBy(() -> climate.historical(latitude, longitude, 0, 13)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theHandbookExampleGivesTheHandbookScenarios() {
        var totals = List.of(170, 175, 180, 183, 185, 187, 190, 196, 201, 205).stream().map(BigDecimal::valueOf).toList();
        var range = ClimateHistory.range(totals);
        assertThat(range.low()).isEqualByComparingTo("175");
        assertThat(range.typical()).isEqualByComparingTo("186");
        assertThat(range.high()).isEqualByComparingTo("201");
        // One missing day removes the month instead of making it look dry.
        var days = LocalDate.parse("2025-01-01").datesUntil(LocalDate.parse("2025-02-01")).toList();
        var values = new ArrayList<BigDecimal>(Collections.nCopies(31, BigDecimal.ONE));
        assertThat(ClimateHistory.monthTotals(days, values)).hasSize(1);
        values.set(4, null);
        assertThat(ClimateHistory.monthTotals(days, values)).isEmpty();
    }

    @Test
    void alertsSavedBeforeOwnersGoToTheFirstFarmerOnly() {
        var old = conditions.createCondition(DEMO_FARM, new AlertService.ConditionRequest("Old", AlertRule.Metric.ET0_MM,
                AlertEngine.Operator.GTE, BigDecimal.ONE, true, null));
        old.ownerSub = null;
        rules.saveAndFlush(old);
        backfill.claimFor("ahmed");
        backfill.claimFor("salma");
        assertThat(conditions.conditions(DEMO_FARM)).extracting(rule -> rule.name).contains("Old");
        conditions.deleteCondition(DEMO_FARM, old.id);
    }

    @Test
    void theClimatePeriodMovesOnlyWhenTheLastYearIsComplete() {
        assertThat(ClimateService.lastFullYear(LocalDate.of(2026, 12, 31))).isEqualTo(2025);
        assertThat(ClimateService.lastFullYear(LocalDate.of(2027, 1, 5))).isEqualTo(2025);
        assertThat(ClimateService.lastFullYear(LocalDate.of(2027, 1, 6))).isEqualTo(2026);

        List<LocalDate> days = LocalDate.of(2026, 1, 1).datesUntil(LocalDate.of(2027, 1, 1)).toList();
        List<BigDecimal> values = new ArrayList<>(java.util.Collections.nCopies(days.size(), BigDecimal.ONE));
        ClimateService.requireFullYear(new ClimateHistory.Daily(days, values, values, values), 2026);
        values.set(days.size() - 1, null); // 31 December is not published yet
        assertThatThrownBy(() -> ClimateService.requireFullYear(new ClimateHistory.Daily(days, values, values, values), 2026))
                .isInstanceOf(WeatherUnavailableException.class).hasMessageContaining("2026");
    }
}
