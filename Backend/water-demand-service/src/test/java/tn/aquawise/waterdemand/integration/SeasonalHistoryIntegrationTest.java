package tn.aquawise.waterdemand.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tn.aquawise.waterdemand.calculator.SeasonInputs;
import tn.aquawise.waterdemand.calculator.SeasonMonth;
import tn.aquawise.waterdemand.client.ms1.FarmPlotClient;
import tn.aquawise.waterdemand.client.ms2.ClimateClient;
import tn.aquawise.waterdemand.client.ms3.CropSuitabilityClient;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;
import tn.aquawise.waterdemand.entity.SeasonalEstimate;
import tn.aquawise.waterdemand.entity.SeasonalEstimateMonth;
import tn.aquawise.waterdemand.repository.SeasonalEstimateStore;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Saved seasonal estimates with a real database and mocked MS1, MS2 and MS3.
 * H2 by default. SEASON_TEST_DB_URL can point to an EMPTY, disposable MySQL database whose name contains "test":
 * this class deletes the seasonal rows before every test, so setUp() refuses any other address.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=${SEASON_TEST_DB_URL:jdbc:h2:mem:ms4-season-test;MODE=MySQL;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=${SEASON_TEST_DB_USER:sa}",
        "spring.datasource.password=${SEASON_TEST_DB_PASSWORD:}",
        "spring.jpa.hibernate.ddl-auto=update", // as in Docker Compose
        "eureka.client.enabled=false"
})
@ActiveProfiles("test")
class SeasonalHistoryIntegrationTest {
    private static final String PATH = "/api/v1/water-estimates/season";
    private static final String OWNER = "season-owner";
    private static final UUID PLANTING = UUID.fromString("7b0c0000-0000-4000-8000-000000000012");
    private static final UUID PLOT = UUID.fromString("c41d0000-0000-4000-8000-000000000007");
    private static final UUID FARM = UUID.fromString("9e2b0000-0000-4000-8000-000000000003");
    private static final LocalDate LAST_DAY = LocalDate.of(2027, 8, 10);
    private static final Instant COMPUTED = Instant.parse("2026-12-30T01:51:11.105760Z");

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate database;
    @Autowired SeasonalEstimateStore store;
    @Autowired ObjectMapper json;
    @MockitoBean CropSuitabilityClient crops;
    @MockitoBean FarmPlotClient farms;
    @MockitoBean ClimateClient climates;

    private MockMvc mvc;

    @BeforeEach
    void setUp() throws Exception {
        try (var connection = database.getDataSource().getConnection()) {
            assertThat(connection.getCatalog()).as("disposable test database").containsIgnoringCase("test");
        }
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        database.update("DELETE FROM seasonal_estimate_month");
        database.update("DELETE FROM seasonal_estimate");
        providersAnswer();
    }

    // ---- Saving and reading ----

    @Test
    void savesTheThreeScenariosWithEveryInput() throws Exception {
        var created = save(3).andExpect(status().isCreated())
                .andExpect(jsonPath("$.label").value("First try"))
                .andExpect(jsonPath("$.fromMonth").value("2027-07"))
                .andExpect(jsonPath("$.months").value(3))
                .andExpect(jsonPath("$.methodVersion").value("fao56-single-kc-v1"))
                .andExpect(jsonPath("$.resultKind").value("SCENARIO"))
                .andExpect(jsonPath("$.demoData").value(false))
                .andExpect(jsonPath("$.inputs.cropCode").value("TOMATO"))
                .andExpect(jsonPath("$.inputs.cropProfileVersion").value(1))
                .andExpect(jsonPath("$.inputs.kcSource").value("FAO-56 Table 12"))
                .andExpect(jsonPath("$.inputs.seasonLastDay").value("2027-08-10"))
                .andExpect(jsonPath("$.inputs.areaM2").value(5000))
                .andExpect(jsonPath("$.inputs.efficiencyFraction").value(0.9))
                .andExpect(jsonPath("$.inputs.climateProvider").value("Open-Meteo archive"))
                .andExpect(jsonPath("$.inputs.climateFromYear").value(2016))
                .andExpect(jsonPath("$.inputs.climateToYear").value(2025))
                .andExpect(jsonPath("$.inputs.climateComputedAt").value(COMPUTED.toString()))
                .andExpect(jsonPath("$.scenarios.length()").value(3))
                // September is absent: the crop leaves the field on 10 August.
                .andExpect(jsonPath("$.scenarios[1].months.length()").value(2))
                .andExpect(jsonPath("$.scenarios[1].months[1].daysInMonth").value(31))
                .andExpect(jsonPath("$.scenarios[1].months[1].seasonDays").value(10))
                .andExpect(jsonPath("$.scenarios[1].months[1].pastMonthEt0Mm").value(186))
                .andExpect(jsonPath("$.scenarios[1].months[1].et0Mm").value(60))
                .andReturn().getResponse();

        // The July volumes of the MS4 handbook.
        assertThat(gross("LOW")).isCloseTo(new BigDecimal("1118.06"), within(new BigDecimal("0.01")));
        assertThat(gross("TYPICAL")).isCloseTo(new BigDecimal("1188.33"), within(new BigDecimal("0.01")));
        assertThat(gross("HIGH")).isCloseTo(new BigDecimal("1284.17"), within(new BigDecimal("0.01")));
        assertThat(rows("seasonal_estimate")).isEqualTo(1);
        assertThat(rows("seasonal_estimate_month")).isEqualTo(6);
        // One read of each provider for the three scenarios.
        verify(climates, times(1)).getHistoricalClimate(any(), any(), anyString());
        verify(farms, times(1)).getPlot(any(), anyString());

        String read = mvc.perform(get(created.getHeader("Location")).principal(() -> OWNER)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(read)).isEqualTo(json.readTree(created.getContentAsString()));
    }

    @Test
    void historyStaysReadableAfterHarvestClimateUpdateAndProviderFailure() throws Exception {
        String location = saved(3);
        String before = body(get(location));
        clearInvocations(crops, farms, climates);

        // MS2 moves to newer years: a new estimate is saved and the old one does not change.
        climate(2017, 2026, "190", false);
        String newer = saved(3);
        assertThat(newer).isNotEqualTo(location);
        assertThat(json.readTree(body(get(location)))).isEqualTo(json.readTree(before));

        // Harvested, then every provider down.
        reset(crops, farms, climates);
        when(crops.getPlanting(any(), anyString())).thenThrow(new IllegalStateException("provider down"));
        assertThat(json.readTree(body(get(location)))).isEqualTo(json.readTree(before));
        mvc.perform(get(PATH).param("plotId", PLOT.toString()).principal(() -> OWNER)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].climateToYear").value(2026))
                .andExpect(jsonPath("$[1].climateToYear").value(2025))
                .andExpect(jsonPath("$[1].totals.LOW.cropUseM3").isNumber())
                .andExpect(jsonPath("$[1].totals.HIGH.grossM3").isNumber());
        compare(id(location), id(newer), OWNER).andExpect(status().isOk());
        verifyNoInteractions(crops, farms, climates);
    }

    @Test
    void unknownEfficiencyIsSavedAsNullAndNeverAsZeroOrOne() throws Exception {
        plot("5000", null);
        save(1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.inputs.efficiencyFraction").value((Object) null))
                .andExpect(jsonPath("$.inputs.efficiencyKind").value("UNKNOWN"))
                .andExpect(jsonPath("$.scenarios[1].totals.cropUseM3").value(1069.5))
                .andExpect(jsonPath("$.scenarios[1].totals.grossM3").value((Object) null))
                .andExpect(jsonPath("$.scenarios[1].totals.grossKind").value("UNKNOWN"));
        assertThat(database.queryForObject("SELECT COUNT(gross_m3) FROM seasonal_estimate_month", Long.class)).isZero();
        assertThat(database.queryForObject("SELECT COUNT(efficiency_fraction) FROM seasonal_estimate", Long.class)).isZero();
    }

    // ---- Duplicates, double clicks, delete and save again ----

    @Test
    void savingTheSameEstimateAgainReturnsTheSavedOne() throws Exception {
        String location = saved(2);
        // The same numbers written differently, and a newer MS2 timestamp: still the same estimate.
        plot("5000.00", "0.900");
        save(2, "Another label", OWNER).andExpect(status().isOk())
                .andExpect(header().string("Location", location))
                .andExpect(jsonPath("$.label").value("First try"));
        assertThat(rows("seasonal_estimate")).isEqualTo(1);
        assertThat(rows("seasonal_estimate_month")).isEqualTo(6);

        plot("5000", "0.8"); // An input changed: this is another estimate.
        save(2).andExpect(status().isCreated());
        save(1).andExpect(status().isCreated()); // Another period too.
        assertThat(rows("seasonal_estimate")).isEqualTo(3);
    }

    @Test
    void eightSavesAtTheSameTimeCreateOneEstimate() throws Exception {
        assertOneCreatedAmongEight();
        assertThat(rows("seasonal_estimate")).isEqualTo(1);
        assertThat(rows("seasonal_estimate_month")).isEqualTo(3);
    }

    @Test
    void aDeletedEstimateIsHiddenKeptInTheDatabaseAndCanBeSavedAgain() throws Exception {
        String location = saved(1);
        String before = body(get(location));
        mvc.perform(delete(location).principal(() -> OWNER)).andExpect(status().isNoContent());

        mvc.perform(get(location).principal(() -> OWNER)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ESTIMATE_NOT_FOUND"));
        mvc.perform(delete(location).principal(() -> OWNER)).andExpect(status().isNotFound());
        mvc.perform(get(PATH).param("plotId", PLOT.toString()).principal(() -> OWNER))
                .andExpect(jsonPath("$.length()").value(0));
        assertThat(rows("seasonal_estimate")).isEqualTo(1);
        assertThat(rows("seasonal_estimate_month")).isEqualTo(3);

        save(1, null, OWNER).andExpect(status().isCreated()).andExpect(header().string("Location", location));
        assertThat(json.readTree(body(get(location)))).isEqualTo(json.readTree(before));
        save(1).andExpect(status().isOk());

        mvc.perform(delete(location).principal(() -> OWNER)).andExpect(status().isNoContent());
        save(1, "New name", OWNER).andExpect(status().isCreated()).andExpect(jsonPath("$.label").value("New name"));
        assertThat(rows("seasonal_estimate")).isEqualTo(1);
        assertThat(rows("seasonal_estimate_month")).isEqualTo(3);
    }

    @Test
    void eightSavesAtTheSameTimeAfterADeleteRestoreItOnce() throws Exception {
        String location = saved(1);
        mvc.perform(delete(location).principal(() -> OWNER)).andExpect(status().isNoContent());
        assertThat(assertOneCreatedAmongEight()).isEqualTo(location);
        assertThat(rows("seasonal_estimate")).isEqualTo(1);
        assertThat(rows("seasonal_estimate_month")).isEqualTo(3);
    }

    @Test
    void aFailureOnOneMonthRollsBackTheWholeEstimate() {
        var past = new SeasonInputs.PastEt0(decimal("175"), decimal("186"), decimal("201"));
        var july = YearMonth.of(2027, 7);
        var inputs = new SeasonInputs(PLANTING, PLOT, FARM, "TOMATO", 1, "FAO-56", LocalDate.of(2027, 4, 1), LAST_DAY,
                decimal("5000"), null, decimal("35.68"), decimal("10.10"), "Open-Meteo archive", 2016, 2025, COMPUTED, false,
                Map.of(july, List.of(decimal("1.15"))), Map.of(7, past));
        var estimate = new SeasonalEstimate(OWNER, null, july, 1, inputs, "f".repeat(64));
        var month = new SeasonMonth(SeasonScenario.LOW, july, 1, decimal("175"), decimal("5"), decimal("1.15"),
                decimal("5.75"), decimal("28.75"), null);
        var twice = List.of(new SeasonalEstimateMonth(estimate.getId(), month), new SeasonalEstimateMonth(estimate.getId(), month));
        assertThatThrownBy(() -> store.save(estimate, twice)).isInstanceOf(DataIntegrityViolationException.class);
        nothingSaved();
    }

    // ---- Refused requests save nothing ----

    @Test
    void anIncompleteAnswerOfAProviderSavesNothing() throws Exception {
        kc(date -> date.getDayOfMonth() == 6 ? null : decimal("1.15"));
        save(1).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("KC_MISSING"))
                .andExpect(jsonPath("$.missing[0]").value("kc 2027-07-06"));
        providersAnswer();

        climate(2016, 2025, null, false);
        save(1).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("ET0_MISSING"))
                .andExpect(jsonPath("$.missing[0]").value("et0 TYPICAL 2027-07"));
        climate(2016, 2025, "300", false); // typical above high
        save(1).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("CLIMATE_INVALID_DATA"));
        when(climates.getHistoricalClimate(any(), any(), anyString())).thenReturn(new ClimateClient.Climate(
                "Open-Meteo archive", 2016, 2025, null, false, months("186")));
        save(1).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("CLIMATE_DATA_MISSING"))
                .andExpect(jsonPath("$.missing[0]").value("computedAt"));
        nothingSaved();
    }

    @Test
    void invalidRequestsAre400WithoutCallingProviders() throws Exception {
        for (String body : List.of("{}", "{\"plantingId\":\"x\"}", request(0, null), request(13, null), "",
                request(1, "x".repeat(101)), request(1, null).replace("2027-07", "July"),
                request(1, null).replace("\"months\":1", "\"months\":1.5"))) {
            mvc.perform(post(PATH).principal(() -> OWNER).header("Authorization", "t").contentType(APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_SEASON_REQUEST"));
        }
        mvc.perform(get(PATH).principal(() -> OWNER)).andExpect(status().isBadRequest());
        mvc.perform(get(PATH + "/not-a-uuid").principal(() -> OWNER)).andExpect(status().isBadRequest());
        verifyNoInteractions(crops, farms, climates);
        nothingSaved();
    }

    @Test
    void ownerResultsAndClimateInTheBodyAreIgnored() throws Exception {
        String forged = """
                {"plantingId":"%s","fromMonth":"2027-07","months":1,"ownerSub":"victim","areaM2":1,"climateToYear":1900,
                 "scenarios":[{"scenario":"LOW","grossM3":1}],"demoData":true}""".formatted(PLANTING);
        mvc.perform(post(PATH).principal(() -> OWNER).header("Authorization", "t").contentType(APPLICATION_JSON).content(forged))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.inputs.areaM2").value(5000))
                .andExpect(jsonPath("$.inputs.climateToYear").value(2025))
                .andExpect(jsonPath("$.demoData").value(false))
                .andExpect(jsonPath("$.scenarios[1].totals.cropUseM3").value(1069.5));
        assertThat(new String(database.queryForObject("SELECT owner_sub FROM seasonal_estimate", byte[].class))).isEqualTo(OWNER);
    }

    // ---- Ownership and comparison ----

    @Test
    void everyEndpointChecksTheOwnerAndBothSidesOfAComparison() throws Exception {
        String mine = saved(1), other = "Season-owner"; // Only one letter is different.
        String theirs = save(1, null, other).andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        assertThat(theirs).isNotEqualTo(mine);
        for (var request : List.of(get(theirs), delete(theirs), get(PATH + "/compare?first=" + id(mine) + "&second=" + id(theirs)),
                get(PATH + "/compare?first=" + id(theirs) + "&second=" + id(mine)))) {
            mvc.perform(request.principal(() -> OWNER)).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ESTIMATE_NOT_OWNED"));
        }
        mvc.perform(get(PATH).param("plotId", PLOT.toString()).principal(() -> OWNER))
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(id(mine)));
        mvc.perform(get(theirs).principal(() -> other)).andExpect(status().isOk());
        mvc.perform(get(mine)).andExpect(status().isUnauthorized());
    }

    @Test
    void comparesTwoSavedEstimates() throws Exception {
        String first = id(saved(1));
        plot("5000", "0.8");
        String second = id(saved(2));
        compare(first, second, OWNER).andExpect(status().isOk())
                .andExpect(jsonPath("$.changedInputs[*].field").value(org.hamcrest.Matchers.contains("months", "efficiencyFraction")))
                .andExpect(jsonPath("$.scenarios[1].cropUseM3.change").value(0))
                .andExpect(jsonPath("$.scenarios[1].grossM3.changePercent").value(org.hamcrest.Matchers.closeTo(12.5, 1e-6)))
                .andExpect(jsonPath("$.monthsOnlyInFirst.length()").value(0))
                .andExpect(jsonPath("$.monthsOnlyInSecond[0]").value("2027-08"));
        compare(first, first, OWNER).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SAME_ESTIMATE"));
        mvc.perform(delete(PATH + "/" + second).principal(() -> OWNER)).andExpect(status().isNoContent());
        compare(first, second, OWNER).andExpect(status().isNotFound());
    }

    // ---- MS5 and Swagger ----

    @Test
    void theInternalEndpointOfMs5KeepsItsJsonAndSavesNothing() throws Exception {
        for (String scenario : List.of("LOW", "TYPICAL", "HIGH")) {
            var answer = json.readTree(internal(scenario, 2).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
            assertThat(answer.propertyNames()).containsExactlyInAnyOrder("plantingId", "plotId", "farmId", "cropCode", "scenario",
                    "resultKind", "methodVersion", "climateSource", "demoData", "months", "note");
            assertThat(answer.path("months").get(0).propertyNames()).containsExactlyInAnyOrder("month", "seasonDays", "et0Mm",
                    "meanKc", "etcMm", "cropUseM3", "grossM3");
            assertThat(answer.path("climateSource").asString()).isEqualTo("Open-Meteo archive 2016-2025");
            assertThat(answer.path("months").get(0).path("month").asString()).isEqualTo("2027-07");
        }
        nothingSaved();
        // Errors keep the ProblemDetail format that MS5 already receives.
        internal("TYPICAL", 13).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.code").doesNotExist());
        kc(date -> null);
        internal("TYPICAL", 1).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void swaggerShowsTheFiveEndpointsAndNotTheInternalOne() throws Exception {
        var docs = json.readTree(mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString());
        var paths = docs.path("paths");
        assertThat(paths.path(PATH).propertyNames()).containsExactlyInAnyOrder("get", "post");
        assertThat(paths.path(PATH + "/{id}").propertyNames()).containsExactlyInAnyOrder("get", "delete");
        assertThat(paths.path(PATH + "/compare").propertyNames()).containsExactly("get");
        assertThat(paths.path(PATH).path("post").path("responses").propertyNames())
                .contains("200", "201", "400", "401", "403", "404", "422", "503");
        assertThat(paths.has("/internal/water-estimates/season")).isFalse();
        // The schemas of the weekly plans are not replaced by the new ones.
        assertThat(docs.path("components").path("schemas").path("Inputs").path("properties").has("weatherProvider")).isTrue();
        assertThat(docs.path("components").path("schemas").path("Totals").path("properties").has("forecastRainMm")).isTrue();
    }

    // ---- Helpers ----

    /** Eight requests wait for each other just before the save. Returns the only Location. */
    private String assertOneCreatedAmongEight() throws Exception {
        var barrier = new CyclicBarrier(8);
        when(climates.getHistoricalClimate(any(), any(), anyString())).thenAnswer(call -> {
            barrier.await(10, TimeUnit.SECONDS);
            return new ClimateClient.Climate("Open-Meteo archive", 2016, 2025, COMPUTED, false, months("186"));
        });
        var pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<MockHttpServletResponse>> answers = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                answers.add(pool.submit(() -> save(1).andReturn().getResponse()));
            }
            List<Integer> codes = new ArrayList<>();
            List<String> locations = new ArrayList<>();
            for (var answer : answers) {
                codes.add(answer.get(20, TimeUnit.SECONDS).getStatus());
                locations.add(answer.get().getHeader("Location"));
            }
            assertThat(codes).containsExactlyInAnyOrder(201, 200, 200, 200, 200, 200, 200, 200);
            assertThat(locations).doesNotContainNull().containsOnly(locations.get(0));
            return locations.get(0);
        } finally {
            pool.shutdownNow();
        }
    }

    private ResultActions save(int months) throws Exception { return save(months, "First try", OWNER); }

    private ResultActions save(int months, String label, String owner) throws Exception {
        return mvc.perform(post(PATH).principal(() -> owner).header("Authorization", "Bearer t")
                .contentType(APPLICATION_JSON).content(request(months, label)));
    }

    private static String request(int months, String label) {
        return "{\"plantingId\":\"%s\",\"fromMonth\":\"2027-07\",\"months\":%d,\"label\":%s}"
                .formatted(PLANTING, months, label == null ? "null" : '"' + label + '"');
    }

    private String saved(int months) throws Exception {
        return save(months).andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
    }

    private ResultActions compare(String first, String second, String owner) throws Exception {
        return mvc.perform(get(PATH + "/compare").param("first", first).param("second", second).principal(() -> owner));
    }

    private ResultActions internal(String scenario, int months) throws Exception {
        return mvc.perform(post("/internal/water-estimates/season").header("Authorization", "Bearer t")
                .contentType(APPLICATION_JSON).content("{\"plantingId\":\"%s\",\"scenario\":\"%s\",\"fromMonth\":\"2027-07\",\"months\":%d}"
                        .formatted(PLANTING, scenario, months)));
    }

    private String body(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.principal(() -> OWNER)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static String id(String location) { return location.substring(location.lastIndexOf('/') + 1); }

    private long rows(String table) { return database.queryForObject("SELECT COUNT(*) FROM " + table, Long.class); }

    private void nothingSaved() {
        assertThat(rows("seasonal_estimate")).isZero();
        assertThat(rows("seasonal_estimate_month")).isZero();
    }

    private BigDecimal gross(String scenario) {
        return database.queryForObject("SELECT gross_m3 FROM seasonal_estimate_month WHERE scenario = ? AND estimate_month = '2027-07'",
                BigDecimal.class, scenario);
    }

    private void providersAnswer() {
        when(crops.getPlanting(eq(PLANTING), anyString())).thenReturn(new CropSuitabilityClient.PlantingSeason(PLANTING, PLOT,
                FARM, "TOMATO", "ACTIVE", LocalDate.of(2027, 4, 1), LAST_DAY));
        kc(date -> decimal("1.15"));
        plot("5000", "0.90");
        climate(2016, 2025, "186", false);
    }

    private void kc(java.util.function.Function<LocalDate, BigDecimal> value) {
        when(crops.getDailyKc(eq(PLANTING), anyString(), anyString(), anyString())).thenAnswer(call -> {
            var from = LocalDate.parse(call.<String>getArgument(1));
            var to = LocalDate.parse(call.<String>getArgument(2));
            return new CropSuitabilityClient.PlantingKc(PLANTING.toString(), PLOT.toString(), FARM.toString(), "TOMATO", 1,
                    "FAO-56 Table 12", from.datesUntil(to.plusDays(1))
                    .map(date -> new CropSuitabilityClient.KcDay(date, "MID", value.apply(date))).toList(), null);
        });
    }

    private void plot(String area, String efficiency) {
        when(farms.getPlot(eq(PLOT), anyString())).thenReturn(new FarmPlotClient.PlotDetails(PLOT.toString(), FARM.toString(),
                decimal(area), decimal("35.68"), decimal("10.10"), "DRIP", decimal(efficiency),
                efficiency == null ? "UNKNOWN" : "DECLARED", false));
    }

    private void climate(int from, int to, String typical, boolean demo) {
        when(climates.getHistoricalClimate(any(), any(), anyString()))
                .thenReturn(new ClimateClient.Climate("Open-Meteo archive", from, to, COMPUTED, demo, months(typical)));
    }

    private static List<ClimateClient.Month> months(String typical) {
        List<ClimateClient.Month> months = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            months.add(new ClimateClient.Month(month, decimal("175"), decimal(typical), decimal("201")));
        }
        return months;
    }

    private static BigDecimal decimal(String value) { return value == null ? null : new BigDecimal(value); }
}
