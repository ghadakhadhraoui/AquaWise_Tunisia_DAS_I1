package tn.aquawise.waterbudget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import feign.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tn.aquawise.waterbudget.client.*;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.datasource.url=jdbc:h2:mem:supply"})
@ActiveProfiles("test")
class WaterSupplyTest {
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Africa/Tunis"));
    @Autowired WebApplicationContext context;
    @Autowired IrrigationInbox inbox;
    @Autowired JsonMapper json;
    @MockitoBean FarmClient farms;
    @MockitoBean SeasonClient seasons;
    private MockMvc mvc;
    private UUID farm, plot;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        farm = UUID.randomUUID();
        plot = UUID.randomUUID();
        when(farms.access(any(), anyString())).thenAnswer(call -> new FarmClient.FarmAccess(call.getArgument(0), "ahmed", true));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String owner, String body) throws Exception {
        if (body != null) request.contentType(APPLICATION_JSON).content(body);
        return mvc.perform(request.principal(() -> owner).header("Authorization", "Bearer test"));
    }
    private String basin(boolean storage) {
        return "{\"name\":\"Basin near Plot A\",\"type\":\"BASIN\",\"region\":\"Kairouan\",\"farmId\":\"" + farm + "\"," 
            + (storage ? "\"capacityM3\":200,\"currentLevelM3\":150}" : "\"hasStorage\":false}");
    }
    private void event(boolean plan, Map<String, Object> changes) {
        Map<String, Object> event = new HashMap<>(Map.of("eventId", UUID.randomUUID(), "schemaVersion", 1, "ownerSub", "ahmed",
            "farmId", farm, "plotId", plot, "occurredAt", Instant.now().toString()));
        event.putAll(changes);
        var message = MessageBuilder.withBody(json.writeValueAsBytes(event)).build();
        // RabbitMQ can redeliver the very same event after a lost acknowledgement.
        for (int delivery = 0; delivery < 2; delivery++) {
            if (plan) inbox.receivePlan(message); else inbox.receive(message);
        }
    }
    private static List<Map<String, Object>> days(int count, String volume) {
        return TODAY.datesUntil(TODAY.plusDays(count)).map(day -> Map.<String, Object>of("date", day.toString(),
            "cropUseM3", new BigDecimal("34.5"), "grossM3", new BigDecimal(volume))).toList();
    }
    private ResultActions supply(String owner) throws Exception {
        return send(get("/api/v1/water-supply-status").param("farmId", farm.toString()), owner, null);
    }

    @Test
    void aBasinIsProjectedFromThePlanAndTheRecords() throws Exception {
        send(post("/api/v1/water-sources"), "ahmed", basin(true)).andExpect(status().isCreated());
        supply("ahmed").andExpect(status().isOk()).andExpect(jsonPath("$.storageProjection.missing[0]").value("waterPlan"));
        UUID plan = UUID.randomUUID(), record = UUID.randomUUID();
        event(true, Map.of("eventType", "WaterPlanRevised", "planId", plan, "revision", 2, "days", days(7, "38.33")));
        event(true, Map.of("eventType", "WaterPlanCreated", "planId", plan, "revision", 1, "days", days(7, "1")));
        send(get("/api/water-plans"), "ahmed", null).andExpect(status().isOk()).andExpect(jsonPath("$[?(@.planId == '" + plan + "')].revision", org.hamcrest.Matchers.hasSize(7)));
        send(get("/api/water-plans"), "sami", null).andExpect(jsonPath("$.length()").value(0));
        send(post("/api/v1/water-deliveries"), "ahmed", "{\"farmId\":\"" + farm + "\",\"expectedDate\":\"" + TODAY.plusDays(3) + "\",\"expectedVolumeM3\":100}")
            .andExpect(status().isCreated());
        supply("ahmed").andExpect(jsonPath("$.storageProjection.confirmedOnly.firstUncoveredDate").value(TODAY.plusDays(3).toString()))
            .andExpect(jsonPath("$.storageProjection.withExpected.firstUncoveredDate").value(TODAY.plusDays(6).toString()))
            .andExpect(jsonPath("$.deliveries[0].status").value("EXPECTED"));

        var recorded = Map.<String, Object>of("eventType", "IrrigationRecorded", "recordId", record, "date", TODAY.toString(), "volumeM3", 36, "volumeKind", "DECLARED");
        event(false, recorded);
        event(false, recorded);
        supply("ahmed").andExpect(jsonPath("$.storageProjection.confirmedOnly.days[0].useM3").value(36.0));
        send(get("/api/v1/irrigation-receipts/" + record), "ahmed", null).andExpect(status().isOk());
        event(false, Map.of("eventType", "IrrigationDeleted", "recordId", record));
        supply("ahmed").andExpect(jsonPath("$.storageProjection.confirmedOnly.days[0].useM3").value(38.33));
        send(get("/api/v1/irrigation-receipts/" + record), "ahmed", null).andExpect(status().isNotFound());
        event(false, Map.of("eventType", "IrrigationRecorded", "recordId", record, "date", TODAY.toString(), "volumeM3", 36,
            "volumeKind", "DECLARED", "occurredAt", Instant.now().minusSeconds(60).toString()));
        send(get("/api/v1/irrigation-receipts/" + record), "ahmed", null).andExpect(status().isNotFound());
    }

    @Test
    void aDeletedPlanIsForgottenAndAnOldDeleteIsIgnored() throws Exception {
        UUID plan = UUID.randomUUID();
        String rows = "$[?(@.planId == '" + plan + "')]";
        event(true, Map.of("eventType", "WaterPlanCreated", "planId", plan, "revision", 1, "days", days(7, "38.33")));
        event(true, Map.of("eventType", "WaterPlanDeleted", "planId", plan, "revision", 1, "days", List.of()));
        send(get("/api/water-plans"), "ahmed", null).andExpect(jsonPath(rows, org.hamcrest.Matchers.hasSize(0)));
        event(true, Map.of("eventType", "WaterPlanRevised", "planId", plan, "revision", 2, "days", days(3, "38.33")));
        event(true, Map.of("eventType", "WaterPlanDeleted", "planId", plan, "revision", 1, "days", List.of()));
        send(get("/api/water-plans"), "ahmed", null).andExpect(jsonPath(rows, org.hamcrest.Matchers.hasSize(3)));
    }

    @Test
    void aCanalTurnHasNoBalanceAndNoDate() throws Exception {
        send(post("/api/v1/water-sources"), "ahmed", basin(false)).andExpect(status().isCreated()).andExpect(jsonPath("$.capacityM3").isEmpty());
        event(true, Map.of("eventType", "WaterPlanCreated", "planId", UUID.randomUUID(), "revision", 1, "days", days(7, "38.33")));
        String delivery = send(post("/api/v1/water-deliveries"), "ahmed", "{\"farmId\":\"" + farm + "\",\"expectedDate\":\"" + TODAY.minusDays(2) + "\"}")
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = json.readTree(delivery).path("id").asString();
        send(patch("/api/v1/water-deliveries/" + id + "/received"), "ahmed", "{\"receivedDate\":\"" + TODAY + "\",\"durationMin\":360}")
            .andExpect(status().isOk()).andExpect(jsonPath("$.volumeKind").value("UNKNOWN"));
        String answer = supply("ahmed").andExpect(status().isOk()).andExpect(jsonPath("$.storageProjection").isEmpty())
            .andExpect(jsonPath("$.deliveries[0].daysLate").value(2))
            .andExpect(jsonPath("$.plannedDemandContext.grossM3").value(268.31)).andReturn().getResponse().getContentAsString();
        assertThat(answer).doesNotContain("depletion", "enough", "short", "firstUncoveredDate");
        send(post("/api/v1/storage-readings"), "ahmed", "{\"farmId\":\"" + farm + "\",\"volumeM3\":10}").andExpect(status().isUnprocessableContent());
        send(patch("/api/v1/water-deliveries/" + id + "/received"), "sami", "{\"receivedDate\":\"" + TODAY + "\"}").andExpect(status().isForbidden());
    }

    @Test
    void everyFarmerSeesOnlyHisOwnSources() throws Exception {
        String saved = send(post("/api/water-sources"), "ahmed", basin(true)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String path = "/api/water-sources/" + json.readTree(saved).path("id").asLong();
        assertThat(saved).doesNotContain("ownerSub");
        send(post("/api/water-sources"), "ahmed", basin(true)).andExpect(status().isConflict());
        send(post("/api/water-sources"), "sami", basin(true).replace(farm.toString(), UUID.randomUUID().toString())).andExpect(status().isForbidden());
        send(get(path), "sami", null).andExpect(status().isForbidden());
        send(put(path), "sami", basin(true)).andExpect(status().isForbidden());
        send(delete(path), "sami", null).andExpect(status().isForbidden());
        send(get("/api/water-sources"), "sami", null).andExpect(jsonPath("$.length()").value(0));
        supply("sami").andExpect(status().isForbidden());
        // The first version of the form, without a farm, still works.
        String old = "{\"name\":\"Lac\",\"type\":\"LAC\",\"region\":\"Tunis\",\"capacityM3\":1000,\"currentLevelM3\":250}";
        send(post("/api/water-sources"), "emna", old).andExpect(status().isCreated());
        send(get("/api/water-sources/summary"), "emna", null).andExpect(jsonPath("$.fillRatePercent").value(25.0));
        send(post("/api/water-sources"), "emna", old.replace("250", "2500")).andExpect(status().isBadRequest());
        send(put(path), "ahmed", basin(true)).andExpect(status().isOk());
        send(delete(path), "ahmed", null).andExpect(status().isNoContent());
        supply("ahmed").andExpect(status().isNotFound());
    }

    @Test
    void theSeasonShowsThreeScenariosNextToTheDeliveries() throws Exception {
        UUID planting = UUID.randomUUID();
        send(post("/api/v1/water-sources"), "ahmed", basin(true)).andExpect(status().isCreated());
        send(post("/api/v1/water-deliveries"), "ahmed", "{\"farmId\":\"" + farm + "\",\"expectedDate\":\"2027-07-08\",\"expectedVolumeM3\":100}").andExpect(status().isCreated());
        when(seasons.season(any(), anyString())).thenAnswer(call -> {
            String scenario = call.<SeasonClient.Request>getArgument(0).scenario();
            var gross = new BigDecimal(Map.of("LOW", "1118.06", "TYPICAL", "1188.33", "HIGH", "1284.17").get(scenario));
            return new SeasonClient.Season(planting, plot, farm, "TOMATO", "OPEN_METEO 2017-2026", false,
                List.of(new SeasonClient.Month("2027-07", 31, new BigDecimal("1000"), gross)));
        });
        var request = "/api/v1/seasonal-water-budget?plantingId=" + planting + "&months=1&from=2027-07";
        send(get(request), "ahmed", null).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("AVAILABLE"))
            .andExpect(jsonPath("$.months[0].lowM3").value(1118.06)).andExpect(jsonPath("$.months[0].highM3").value(1284.17))
            .andExpect(jsonPath("$.months[0].declaredDeliveriesM3").value(100.0)).andExpect(jsonPath("$.latestReading.volumeM3").value(150.0));
        org.mockito.Mockito.doThrow(new RetryableException(503, "down", Request.HttpMethod.POST, (Long) null,
            Request.create(Request.HttpMethod.POST, "/", Map.of(), null, null, null))).when(seasons).season(any(), anyString());
        send(get(request), "ahmed", null).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SCENARIO_UNAVAILABLE"))
            .andExpect(jsonPath("$.months.length()").value(0));
    }
}
