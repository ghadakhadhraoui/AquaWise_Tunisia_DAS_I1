package tn.aquawise.waterdemand.integration;

import tn.aquawise.waterdemand.dto.request.WeeklyPlanRequest;
import tn.aquawise.waterdemand.dto.response.WeeklyPlanResponse;
import tn.aquawise.waterdemand.exception.ProviderException;
import tn.aquawise.waterdemand.repository.WeeklyPlanStore;
import tn.aquawise.waterdemand.service.WeeklyPlanProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:ms4-weekly-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "eureka.client.enabled=false"
})
@ActiveProfiles("test")
@Import(WeeklyPlanIntegrationTest.FixtureConfiguration.class)
class WeeklyPlanIntegrationTest {
    private static final String PATH = "/api/v1/water-estimates/week";
    private static final String OWNER = "fixture-owner";
    private static final UUID PLANTING = UUID.fromString("7b0c0000-0000-4000-8000-000000000012");
    private static final UUID PLOT = UUID.fromString("c41d0000-0000-4000-8000-000000000007");
    private static final UUID FARM = UUID.fromString("9e2b0000-0000-4000-8000-000000000003");
    private static final LocalDate START = LocalDate.of(2027, 7, 5);
    private static final Instant FETCHED = Instant.parse("2027-07-04T18:02:00Z");
    private static final WeeklyPlanProvider.Location LOCATION =
            new WeeklyPlanProvider.Location(decimal("35.68"), decimal("10.10"));

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate database;
    @Autowired WeeklyPlanProvider fixture;
    @Autowired WeeklyPlanStore store;
    @Autowired ObjectMapper json;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        database.update("DELETE FROM plan_event");
        database.update("DELETE FROM daily_estimate");
        database.update("DELETE FROM week_estimate");
        database.update("DELETE FROM week_plan");
        reset(fixture);
        stubPlanting(Map.of());
        stubPlot(decimal("0.90"));
        stubWeather(Map.of(), false);
    }

    @Test
    void oneDayUsesTheDocumentedFormulaAndProviderOrder() throws Exception {
        create(1, OWNER).andExpect(status().isCreated())
                .andExpect(jsonPath("$.days.length()").value(1))
                .andExpect(jsonPath("$.days[0].etcMm").value(6.9))
                .andExpect(jsonPath("$.days[0].cropUseM3").value(34.5))
                .andExpect(jsonPath("$.days[0].grossM3")
                        .value(comparesEqualTo(decimal("38.333333333333333333333333333333")), BigDecimal.class))
                .andExpect(jsonPath("$.totals.cropUseM3").value(34.5));
        var order = inOrder(fixture);
        order.verify(fixture).planting(PLANTING, START, START, OWNER);
        order.verify(fixture).plot(PLOT, FARM, OWNER);
        order.verify(fixture).weather(LOCATION, START, START, OWNER);
    }

    @Test
    void sevenDaysKeepFullPrecisionAndDoNotSubtractRain() throws Exception {
        create(7, OWNER).andExpect(status().isCreated())
                .andExpect(jsonPath("$.days.length()").value(7))
                .andExpect(jsonPath("$.totals.etcMm").value(48.3))
                .andExpect(jsonPath("$.totals.cropUseM3").value(241.5))
                .andExpect(jsonPath("$.totals.grossM3")
                        .value(comparesEqualTo(decimal("268.333333333333333333333333333331")), BigDecimal.class))
                .andExpect(jsonPath("$.totals.forecastRainMm").value(70));
        assertThat(database.queryForObject("SELECT SUM(gross_m3) FROM daily_estimate", BigDecimal.class))
                .isEqualByComparingTo("268.333333333333333333333333333331");
    }

    @Test
    void usesEachDaysEt0AndKc() throws Exception {
        stubPlanting(Map.of(START.plusDays(1), decimal("0.8")));
        stubWeather(Map.of(START.plusDays(1), new WeeklyPlanProvider.WeatherDay(decimal("8"), decimal("20"))), false);
        create(2, OWNER).andExpect(status().isCreated())
                .andExpect(jsonPath("$.days[1].etcMm").value(6.4))
                .andExpect(jsonPath("$.days[1].cropUseM3").value(32))
                .andExpect(jsonPath("$.totals.cropUseM3").value(66.5))
                .andExpect(jsonPath("$.totals.forecastRainMm").value(30));
    }

    @Test
    void unknownEfficiencyLeavesGrossVolumesNull() throws Exception {
        stubPlot(null);
        var response = create(1, OWNER).andExpect(status().isCreated())
                .andExpect(jsonPath("$.inputs.efficiencyKind").value("UNKNOWN"))
                .andExpect(jsonPath("$.days[0].grossKind").value("UNKNOWN"))
                .andExpect(jsonPath("$.totals.grossKind").value("UNKNOWN"))
                .andReturn().getResponse();
        var body = json.readTree(response.getContentAsString());
        assertThat(body.path("inputs").path("efficiencyFraction").isNull()).isTrue();
        assertThat(body.path("days").get(0).path("grossM3").isNull()).isTrue();
        assertThat(body.path("totals").path("grossM3").isNull()).isTrue();
        assertThat(database.queryForObject("SELECT gross_m3 FROM daily_estimate", BigDecimal.class)).isNull();
    }

    @Test
    void rejectsInvalidProviderEfficiency() throws Exception {
        for (String invalid : List.of("0", "1.01")) {
            stubPlot(decimal(invalid));
            create(1, OWNER).andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.missing[0]").value("efficiencyFraction"));
        }
        emptyDatabase();
    }

    @Test
    void rejectsInvalidDayCountAndDateRangeWithoutCallingProviders() throws Exception {
        create(8, OWNER).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_WEEK_REQUEST"));
        mvc.perform(post(PATH).principal(() -> OWNER).contentType(APPLICATION_JSON)
                        .content(body(LocalDate.of(9999, 12, 31), 2)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"));
        mvc.perform(post(PATH).principal(() -> OWNER).contentType(APPLICATION_JSON)
                        .content("""
                                {"plantingId":"%s","startDate":"%s","days":1.5}
                                """.formatted(PLANTING, START)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_WEEK_REQUEST"));
        verifyNoInteractions(fixture);
    }

    @Test
    void reportsMissingEt0ByDateAndSavesNothing() throws Exception {
        stubWeather(Map.of(START, new WeeklyPlanProvider.WeatherDay(null, decimal("0"))), false);
        create(1, OWNER).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ET0_MISSING"))
                .andExpect(jsonPath("$.missing[0]").value("et0Mm 2027-07-05"));
        emptyDatabase();
    }

    @Test
    void reportsMissingKcAndDoesNotCallMs1OrMs2() throws Exception {
        when(fixture.planting(eq(PLANTING), any(), any(), anyString()))
                .thenReturn(new WeeklyPlanProvider.Planting(PLOT, FARM, "TOMATO", 1, Map.of(), true));
        create(1, OWNER).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("KC_MISSING"))
                .andExpect(jsonPath("$.missing[0]").value("kc 2027-07-05"));
        verify(fixture, never()).plot(any(), any(), anyString());
        verify(fixture, never()).weather(any(), any(), any(), anyString());
        emptyDatabase();
    }

    @Test
    void preservesStaleWeatherProvenance() throws Exception {
        stubWeather(Map.of(), true);
        String path = planLocation(1, OWNER);
        mvc.perform(get(path).principal(() -> OWNER)).andExpect(status().isOk())
                .andExpect(jsonPath("$.inputs.weatherStale").value(true))
                .andExpect(jsonPath("$.inputs.weatherFetchedAt").value(FETCHED.toString()))
                .andExpect(jsonPath("$.inputs.weatherProvider").value("TEST_FIXTURE_WEATHER"))
                .andExpect(jsonPath("$.inputs.weatherKind").value("FORECAST"));
    }

    @Test
    void providerFailureDoesNotCreateAnyRows() throws Exception {
        when(fixture.weather(any(), any(), any(), anyString()))
                .thenThrow(new ProviderException(ProviderException.Kind.UNAVAILABLE));
        create(1, OWNER).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("WEATHER_UNAVAILABLE"));
        emptyDatabase();
    }

    @Test
    void savesThePlanAndItsEventEvenWithoutRabbitMq() throws Exception {
        var response = create(7, OWNER).andExpect(status().isCreated())
                .andExpect(jsonPath("$.revision").value(1))
                .andExpect(jsonPath("$.demoData").value(true))
                .andExpect(jsonPath("$.methodVersion").value("fao56-single-kc-v1"))
                .andReturn().getResponse();
        assertThat(response.getHeader("Location")).startsWith(PATH + "/");
        assertThat(rows("week_plan")).isEqualTo(1);
        assertThat(rows("week_estimate")).isEqualTo(1);
        assertThat(rows("daily_estimate")).isEqualTo(7);
        // No RabbitMQ in this test: the plan is saved and its event waits to be sent again.
        assertThat(database.queryForObject("""
                SELECT COUNT(*) FROM plan_event e JOIN week_estimate w ON w.event_id = e.event_id WHERE e.published = FALSE
                """, Long.class)).isEqualTo(1);
        assertThat(database.queryForObject("SELECT routing_key FROM plan_event", String.class)).isEqualTo("water.plan.created");
    }

    @Test
    void getsTheCommittedPlanWithoutProviderCalls() throws Exception {
        var created = create(7, OWNER).andExpect(status().isCreated()).andReturn().getResponse();
        clearInvocations(fixture);
        mvc.perform(get(created.getHeader("Location")).principal(() -> OWNER))
                .andExpect(status().isOk())
                .andExpect(content().json(created.getContentAsString()));
        verifyNoInteractions(fixture);
    }

    @Test
    void recomputingRetainsTheIdAndAllPriorRevisionRows() throws Exception {
        var first = planLocation(2, OWNER);
        var next = create(3, OWNER).andExpect(status().isCreated())
                .andExpect(header().string("Location", first))
                .andExpect(jsonPath("$.revision").value(2)).andReturn().getResponse();
        mvc.perform(get(first).principal(() -> OWNER)).andExpect(status().isOk())
                .andExpect(content().json(next.getContentAsString()));
        mvc.perform(get(PATH).param("plotId", PLOT.toString()).principal(() -> OWNER)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].revision").value(2));
        mvc.perform(get(PATH).param("plotId", PLOT.toString()).principal(() -> "someone-else")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        assertThat(rows("week_plan")).isEqualTo(1);
        assertThat(rows("week_estimate")).isEqualTo(2);
        assertThat(rows("daily_estimate")).isEqualTo(5);
    }

    @Test
    void concurrentInitialRequestsCreateTwoRevisionsOfOnePlan() throws Exception {
        var barrier = new CyclicBarrier(2);
        when(fixture.weather(any(), any(), any(), anyString())).thenAnswer(call -> {
            barrier.await(10, TimeUnit.SECONDS);
            return weather(Map.of(), false);
        });
        var pool = Executors.newFixedThreadPool(2);
        try {
            var a = pool.submit(() -> create(1, OWNER).andExpect(status().isCreated()).andReturn().getResponse());
            var b = pool.submit(() -> create(1, OWNER).andExpect(status().isCreated()).andReturn().getResponse());
            var first = a.get(15, TimeUnit.SECONDS);
            var second = b.get(15, TimeUnit.SECONDS);
            assertThat(first.getHeader("Location")).isEqualTo(second.getHeader("Location"));
        } finally {
            pool.shutdownNow();
        }
        assertThat(rows("week_plan")).isEqualTo(1);
        assertThat(database.queryForList("SELECT revision FROM week_estimate ORDER BY revision", Integer.class))
                .containsExactly(1, 2);
    }

    @Test
    void rollsBackIdentityRevisionAndDaysWhenADailyInsertViolatesAConstraint() throws Exception {
        var request = new WeeklyPlanRequest(PLANTING, START, 2);
        var inputs = new WeeklyPlanResponse.Inputs(decimal("5000"), null, "UNKNOWN", "TOMATO", 1,
                "TEST_FIXTURE_WEATHER", FETCHED, false, "FORECAST");
        var day = new WeeklyPlanResponse.Day(START, decimal("6"), decimal("1.15"), decimal("10"),
                decimal("6.9"), decimal("34.5"), null, "UNKNOWN");
        assertThatThrownBy(() -> store.save(OWNER, request, START.plusDays(1), PLOT, FARM, inputs, List.of(day, day), true))
                .isInstanceOf(DataIntegrityViolationException.class);
        emptyDatabase();

        planLocation(1, OWNER);
        assertThatThrownBy(() -> store.save(OWNER, request, START.plusDays(1), PLOT, FARM, inputs, List.of(day, day), true))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(rows("week_estimate")).isEqualTo(1);
        assertThat(rows("daily_estimate")).isEqualTo(1);
        assertThat(database.queryForObject("SELECT latest_revision FROM week_plan", Integer.class)).isEqualTo(1);
    }

    @Test
    void scopesPlanIdentityAndRetrievalToTheAuthenticatedOwner() throws Exception {
        String first = planLocation(1, OWNER);
        mvc.perform(get(first).principal(() -> "Fixture-owner")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLAN_NOT_OWNED"));
        assertThat(planLocation(1, "Fixture-owner")).isNotEqualTo(first);
        mvc.perform(get(PATH + "/" + UUID.randomUUID()).principal(() -> OWNER)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLAN_NOT_FOUND"));
    }

    @Test
    void doesNotTrustAnOwnerHeaderOrRequestField() throws Exception {
        mvc.perform(post(PATH).header("ownerSub", OWNER).contentType(APPLICATION_JSON)
                        .content("""
                                {"plantingId":"%s","startDate":"%s","days":1,"ownerSub":"fixture-owner"}
                                """.formatted(PLANTING, START)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        verifyNoInteractions(fixture);
        emptyDatabase();
    }

    @Test
    void preservesThePreviewAndDocumentsTheActivatedWeeklyRoutes() throws Exception {
        mvc.perform(get("/api/v1/water-estimates/preview")
                        .param("et0", "6").param("kc", "1.15").param("areaM2", "5000").param("efficiency", "0.9"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cropUseM3").value(34.5));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['" + PATH + "'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['" + PATH + "'].post.responses['503']").exists())
                .andExpect(jsonPath("$.paths['" + PATH + "/{planId}'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/actuator/health']").doesNotExist());
    }

    @Test
    void theCreatedEventHasEveryFieldThatMs5AndMs6Read() throws Exception {
        var plan = json.readTree(create(2, OWNER).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString());
        String body = database.queryForObject("SELECT body FROM plan_event", String.class);
        // The exact decimals are sent (readTree below would read them as a double).
        assertThat(body).contains("\"grossM3\":38.333333333333333333333333333333");
        var event = json.readTree(body);
        assertThat(UUID.fromString(event.path("eventId").asString())).isNotNull();
        assertThat(event.path("eventType").asString()).isEqualTo("WaterPlanCreated");
        assertThat(event.path("schemaVersion").asInt()).isEqualTo(1);
        assertThat(Instant.parse(event.path("occurredAt").asString())).isNotNull();
        assertThat(event.path("producer").asString()).isEqualTo("ms4-water-demand");
        assertThat(event.path("planId").asString()).isEqualTo(plan.path("planId").asString());
        assertThat(event.path("revision").asInt()).isEqualTo(1);
        assertThat(event.path("ownerSub").asString()).isEqualTo(OWNER);
        assertThat(event.path("plotId").asString()).isEqualTo(PLOT.toString());
        assertThat(event.path("farmId").asString()).isEqualTo(FARM.toString());
        assertThat(event.path("plantingId").asString()).isEqualTo(PLANTING.toString());
        assertThat(event.path("days").size()).isEqualTo(2);
        assertThat(event.path("days").get(0).path("date").asString()).isEqualTo(START.toString());
        assertThat(event.path("days").get(0).path("cropUseM3").decimalValue()).isEqualByComparingTo("34.5");
    }

    @Test
    void updateRecalculatesTheSamePlanAsANewRevision() throws Exception {
        String location = planLocation(7, OWNER);
        stubWeather(Map.of(START, new WeeklyPlanProvider.WeatherDay(decimal("8"), decimal("0"))), false);
        mvc.perform(put(location).principal(() -> OWNER).contentType(APPLICATION_JSON).content("{\"days\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planId").value(location.substring(location.lastIndexOf('/') + 1)))
                .andExpect(jsonPath("$.revision").value(2))
                .andExpect(jsonPath("$.days.length()").value(3))
                .andExpect(jsonPath("$.days[0].etcMm").value(9.2)); // new forecast: 8 mm x Kc 1.15
        mvc.perform(get(location).principal(() -> OWNER)).andExpect(jsonPath("$.revision").value(2));
        assertThat(database.queryForList("SELECT routing_key FROM plan_event", String.class))
                .containsExactlyInAnyOrder("water.plan.created", "water.plan.revised");
        assertThat(rows("week_estimate")).isEqualTo(2);
    }

    @Test
    void updateChecksTheOwnerThePlanAndTheDayCount() throws Exception {
        String location = planLocation(1, OWNER);
        mvc.perform(put(location).principal(() -> "someone-else").contentType(APPLICATION_JSON).content("{\"days\":2}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("PLAN_NOT_OWNED"));
        mvc.perform(put(PATH + "/" + UUID.randomUUID()).principal(() -> OWNER).contentType(APPLICATION_JSON)
                        .content("{\"days\":2}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PLAN_NOT_FOUND"));
        mvc.perform(put(location).principal(() -> OWNER).contentType(APPLICATION_JSON).content("{\"days\":8}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_WEEK_REQUEST"));
        mvc.perform(put(location).principal(() -> OWNER).contentType(APPLICATION_JSON).content("{\"days\":2.5}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_WEEK_REQUEST"));
        assertThat(rows("week_estimate")).isEqualTo(1);
    }

    @Test
    void deleteHidesThePlanKeepsItsHistoryAndPublishesDeleted() throws Exception {
        String location = planLocation(2, OWNER);
        create(3, OWNER).andExpect(status().isCreated());
        mvc.perform(delete(location).principal(() -> "someone-else")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLAN_NOT_OWNED"));

        mvc.perform(delete(location).principal(() -> OWNER)).andExpect(status().isNoContent());

        mvc.perform(get(location).principal(() -> OWNER)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLAN_NOT_FOUND"));
        mvc.perform(get(PATH).param("plotId", PLOT.toString()).principal(() -> OWNER))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete(location).principal(() -> OWNER)).andExpect(status().isNotFound());
        assertThat(rows("week_plan")).isEqualTo(1);
        assertThat(rows("week_estimate")).isEqualTo(2);
        assertThat(rows("daily_estimate")).isEqualTo(5);
        var event = json.readTree(database.queryForObject(
                "SELECT body FROM plan_event WHERE routing_key = 'water.plan.deleted'", String.class));
        assertThat(event.path("eventType").asString()).isEqualTo("WaterPlanDeleted");
        assertThat(event.path("revision").asInt()).isEqualTo(2);
        assertThat(event.path("plotId").asString()).isEqualTo(PLOT.toString());
        assertThat(event.path("days").size()).isZero();
    }

    @Test
    void calculatingADeletedPlanAgainBringsItBackAsTheNextRevision() throws Exception {
        String location = planLocation(1, OWNER);
        mvc.perform(delete(location).principal(() -> OWNER)).andExpect(status().isNoContent());
        create(1, OWNER).andExpect(status().isCreated())
                .andExpect(header().string("Location", location))
                .andExpect(jsonPath("$.revision").value(2));
        mvc.perform(get(location).principal(() -> OWNER)).andExpect(status().isOk());
    }

    @Test
    void revisionsListEveryRevisionOldestFirst() throws Exception {
        String location = planLocation(2, OWNER);
        create(5, OWNER).andExpect(status().isCreated());
        mvc.perform(get(location + "/revisions").principal(() -> OWNER)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].revision").value(1))
                .andExpect(jsonPath("$[0].days.length()").value(2))
                .andExpect(jsonPath("$[1].revision").value(2))
                .andExpect(jsonPath("$[1].days.length()").value(5));
        mvc.perform(get(location + "/revisions").principal(() -> "someone-else")).andExpect(status().isForbidden());
    }

    private ResultActions create(int days, String owner) throws Exception {
        return mvc.perform(post(PATH).principal(() -> owner).contentType(APPLICATION_JSON).content(body(START, days)));
    }

    private String planLocation(int days, String owner) throws Exception {
        return create(days, owner).andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
    }

    private static String body(LocalDate start, int days) {
        return """
                {"plantingId":"%s","startDate":"%s","days":%d}
                """.formatted(PLANTING, start, days);
    }

    private long rows(String table) {
        return database.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
    }

    private void emptyDatabase() {
        assertThat(rows("week_plan")).isZero();
        assertThat(rows("week_estimate")).isZero();
        assertThat(rows("daily_estimate")).isZero();
    }

    private void stubPlanting(Map<LocalDate, BigDecimal> overrides) {
        Map<LocalDate, BigDecimal> kc = new HashMap<>();
        START.datesUntil(START.plusDays(7)).forEach(date -> kc.put(date, decimal("1.15")));
        kc.putAll(overrides);
        when(fixture.planting(eq(PLANTING), any(), any(), anyString()))
                .thenReturn(new WeeklyPlanProvider.Planting(PLOT, FARM, "TOMATO", 1, kc, true));
    }

    private void stubPlot(BigDecimal efficiency) {
        when(fixture.plot(eq(PLOT), eq(FARM), anyString()))
                .thenReturn(new WeeklyPlanProvider.Plot(decimal("5000"), efficiency, LOCATION, true));
    }

    private void stubWeather(Map<LocalDate, WeeklyPlanProvider.WeatherDay> overrides, boolean stale) {
        when(fixture.weather(eq(LOCATION), any(), any(), anyString())).thenReturn(weather(overrides, stale));
    }

    private static WeeklyPlanProvider.Weather weather(Map<LocalDate, WeeklyPlanProvider.WeatherDay> overrides,
                                                      boolean stale) {
        Map<LocalDate, WeeklyPlanProvider.WeatherDay> days = new HashMap<>();
        START.datesUntil(START.plusDays(7)).forEach(date ->
                days.put(date, new WeeklyPlanProvider.WeatherDay(decimal("6"), decimal("10"))));
        days.putAll(overrides);
        return new WeeklyPlanProvider.Weather("TEST_FIXTURE_WEATHER", FETCHED, stale, days, true);
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixtureConfiguration {
        @Bean
        @org.springframework.context.annotation.Primary
        WeeklyPlanProvider deterministicFixtures() {
            return mock(WeeklyPlanProvider.class);
        }
    }
}
