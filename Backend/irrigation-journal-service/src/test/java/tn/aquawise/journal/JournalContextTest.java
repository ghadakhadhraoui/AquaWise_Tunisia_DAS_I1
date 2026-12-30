package tn.aquawise.journal;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;

/** Weather and notes next to a difference, leaf photos, and the messages for MS5. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JournalContextTest {
    @org.springframework.beans.factory.annotation.Autowired CandidateRepository candidates;
    private static final LocalDate YESTERDAY = LocalDate.now(ZoneId.of("Africa/Tunis")).minusDays(1);
    @Autowired MockMvc mvc;
    @Autowired PlanDayCopyRepository plans;
    @Autowired JournalEventRepository outbox;
    @Autowired ProcessedPlanEventRepository processed;
    @Autowired PlatformTransactionManager transactions;
    @MockitoBean PlotAccessService access;
    @MockitoBean WeatherClient weather;
    @MockitoBean LeafClient python;
    private final UUID plot = UUID.randomUUID(), farm = UUID.randomUUID();

    @BeforeEach
    void owner() {
        when(access.check(plot)).thenReturn(new FarmPlotClient.PlotAccess(plot, farm, "ahmed", true, new BigDecimal("35.68"), new BigDecimal("10.10")));
    }

    private void differentDay() throws Exception {
        PlanDayCopy plan = new PlanDayCopy();
        plan.setPlanId(UUID.randomUUID()); plan.setRevision(1); plan.setPlotId(plot); plan.setDate(YESTERDAY); plan.setGrossM3(new BigDecimal("38.33"));
        plans.save(plan);
        mvc.perform(post("/api/v1/irrigation-records").contentType("application/json").content("{\"plotId\":\"" + plot + "\",\"date\":\""
            + YESTERDAY + "\",\"volumeM3\":60,\"note\":\"pressure was low\"}")).andExpect(status().isCreated());
    }
    private org.springframework.test.web.servlet.ResultActions analytics() throws Exception {
        return mvc.perform(get("/api/v1/irrigation-analytics").param("plotId", plot.toString()).param("from", YESTERDAY.toString()).param("to", YESTERDAY.toString()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.days[0].flag").value("MORE_THAN_PLAN")).andExpect(jsonPath("$.days[0].cause").value("UNKNOWN"))
            .andExpect(jsonPath("$.days[0].context.farmerNote").value("pressure was low"));
    }

    @Test
    void aFlaggedDayShowsTheNoteAndTheWeatherButNoCause() throws Exception {
        when(weather.daily(any(), any(), anyString(), anyString(), any())).thenReturn(new WeatherClient.Weather("OPEN_METEO", false,
            List.of(new WeatherClient.Day(YESTERDAY, new BigDecimal("6.4"), BigDecimal.ZERO, "ESTIMATED"))));
        differentDay();
        analytics().andExpect(jsonPath("$.days[0].context.weather.et0Mm").value(6.4));
    }

    @Test
    void theComparisonWorksWithoutMs2() throws Exception {
        when(weather.daily(any(), any(), anyString(), anyString(), any())).thenThrow(new IllegalStateException("MS2 is stopped"));
        differentDay();
        analytics().andExpect(jsonPath("$.days[0].context.weather").isEmpty());
    }

    @Test
    void standardModeNeverGetsADiseaseName() throws Exception {
        var photo = new MockMultipartFile("file", "leaf.jpg", "image/jpeg", new byte[] {1, 2, 3});
        when(python.screen(any())).thenReturn(Map.of("message", "Visible colour distribution only.", "greenPercent", 80.5));
        mvc.perform(multipart("/api/v1/leaf-checks").file(photo).param("plotId", plot.toString()).param("cropCode", "TOMATO"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("UNCERTAIN")).andExpect(jsonPath("$.greenPercent").value(80.5));
        mvc.perform(get("/api/v1/leaf-checks").param("plotId", plot.toString())).andExpect(jsonPath("$.length()").value(1));
        when(python.screen(any())).thenThrow(new IllegalStateException("stopped"));
        mvc.perform(multipart("/api/v1/leaf-checks").file(photo).param("plotId", plot.toString()).param("cropCode", "TOMATO"))
            .andExpect(status().isServiceUnavailable());
    }

    @Test
    void waterCannotBeRecordedForAFutureDay() throws Exception {
        String body = "{\"plotId\":\"" + plot + "\",\"date\":\"%s\",\"volumeM3\":5}";
        mvc.perform(post("/api/v1/irrigation-records").contentType("application/json").content(body.formatted(YESTERDAY.plusDays(2))))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("An irrigation cannot be recorded for a future day."));
        mvc.perform(post("/api/v1/irrigation-records").contentType("application/json").content(body.formatted(YESTERDAY.plusDays(1))))
            .andExpect(status().isCreated());
    }

    @Test
    void aMessageWaitsWhenRabbitMqIsStopped() {
        outbox.deleteAll();
        var rabbit = mock(RabbitTemplate.class);
        var messaging = new JournalMessaging(rabbit, plans, processed, candidates, outbox, transactions);
        doThrow(new org.springframework.amqp.AmqpConnectException(new java.net.ConnectException())).when(rabbit).send(anyString(), anyString(), any(Message.class));
        var saved = new IrrigationSaved(UUID.randomUUID(), "ahmed", farm, plot, YESTERDAY, null, "UNKNOWN", false, java.time.Instant.now());
        messaging.save(saved);
        messaging.publish(saved);
        assertThat(outbox.findTop50ByPublishedFalseOrderByCreatedAt()).hasSize(1);
        doNothing().when(rabbit).send(anyString(), anyString(), any(Message.class));
        messaging.sendWaiting();
        assertThat(outbox.findTop50ByPublishedFalseOrderByCreatedAt()).isEmpty();
    }

    @Test
    void deletingAtTheSameRevisionRestoresOverlappingPlansAndPreservesJournal() throws Exception {
        var messaging = new JournalMessaging(mock(RabbitTemplate.class), plans, processed, candidates, outbox, transactions);
        UUID older = UUID.randomUUID(), newer = UUID.randomUUID();
        messaging.receive(planMessage(older, 1, "WaterPlanCreated", 10));
        messaging.receive(planMessage(newer, 1, "WaterPlanCreated", 11));
        assertThat(plans.findByPlanId(newer)).hasSize(1);
        mvc.perform(post("/api/v1/irrigation-records").contentType("application/json")
            .content("""
                {"plotId":"%s","date":"%s","volumeM3":12,"note":"applied"}
                """.formatted(plot, YESTERDAY))).andExpect(status().isCreated());
        var deletion = planMessage(newer, 1, "WaterPlanDeleted", 12);
        messaging.receive(deletion);
        messaging.receive(deletion);
        messaging.receive(planMessage(newer, 1, "WaterPlanCreated", 11));
        assertThat(plans.findByPlanId(newer)).isEmpty();
        assertThat(candidates.findByPlanId(newer)).isEmpty();
        assertThat(plans.findByPlanId(older)).hasSize(1);
        messaging.receive(planMessage(older, 1, "WaterPlanDeleted", 13));
        assertThat(plans.findByPlotIdAndDate(plot, YESTERDAY)).isEmpty();
        mvc.perform(get("/api/v1/irrigation-records").param("plotId", plot.toString())
            .param("from", YESTERDAY.toString()).param("to", YESTERDAY.toString()))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].note").value("applied"));
        messaging.receive(planMessage(newer, 2, "WaterPlanRevised", 14));
        messaging.receive(planMessage(newer, 1, "WaterPlanDeleted", 12));
        assertThat(plans.findByPlanId(newer)).hasSize(1);
    }

    private Message planMessage(UUID plan, int revision, String type, int hour) {
        String days = type.equals("WaterPlanDeleted") ? "[]" :
            """
            [{"date":"%s","grossM3":20}]
            """.formatted(YESTERDAY);
        String json = """
            {"eventId":"%s","eventType":"%s","schemaVersion":1,"planId":"%s","revision":%d,
             "plotId":"%s","days":%s,"occurredAt":"2026-01-01T%d:00:00Z"}
            """.formatted(UUID.randomUUID(), type, plan, revision, plot, days, hour);
        return MessageBuilder.withBody(json.getBytes(java.nio.charset.StandardCharsets.UTF_8)).build();
    }

    @Test
    void aShorterRevisionRemovesItsOldDays() {
        var messaging = new JournalMessaging(mock(RabbitTemplate.class), plans, processed, candidates, outbox, transactions);
        UUID plan = UUID.randomUUID();
        for (int revision = 1; revision <= 2; revision++) {
            String second = revision == 1 ? ",{\"date\":\"" + YESTERDAY.plusDays(1) + "\",\"grossM3\":10}" : "";
            messaging.receive(MessageBuilder.withBody(("{\"eventId\":\"" + UUID.randomUUID() + "\",\"eventType\":\"" + (revision == 1 ? "WaterPlanCreated" : "WaterPlanRevised")
                + "\",\"schemaVersion\":1,\"planId\":\"" + plan + "\",\"revision\":" + revision + ",\"plotId\":\"" + plot + "\",\"days\":[{\"date\":\"" + YESTERDAY
                + "\",\"grossM3\":20}" + second + "]}").getBytes()).build());
            assertThat(plans.findByPlanId(plan)).hasSize(3 - revision);
        }
    }

    @Test
    void lateArrivalDoesNotOverrideNewerPlanAndShorteningRestoresEarlierPlan() {
        var messaging = new JournalMessaging(mock(RabbitTemplate.class), plans, processed, candidates, outbox, transactions);
        UUID newer = UUID.randomUUID(), older = UUID.randomUUID();
        for (int hour : new int[]{12, 10, 13}) {
            var event = """
                {"eventId":"%s","eventType":"%s","schemaVersion":1,"planId":"%s","revision":%d,
                 "plotId":"%s","days":[{"date":"%s","grossM3":20}],"occurredAt":"2026-01-01T%d:00:00Z"}
                """.formatted(UUID.randomUUID(), hour == 13 ? "WaterPlanRevised" : "WaterPlanCreated",
                    hour == 10 ? older : newer, hour == 13 ? 2 : 1, plot, hour == 13 ? YESTERDAY.plusDays(1) : YESTERDAY, hour);
            messaging.receive(MessageBuilder.withBody(event.getBytes()).build());
            assertThat(plans.findByPlotIdAndDate(plot, YESTERDAY).orElseThrow().getPlanId())
                .isEqualTo(hour == 13 ? older : newer);
        }
    }
}
