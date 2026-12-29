package tn.aquawise.waterdemand.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.waterdemand.calculator.WaterDemandCalculator;
import tn.aquawise.waterdemand.client.ms1.FarmPlotClient;
import tn.aquawise.waterdemand.client.ms2.WeatherClient;
import tn.aquawise.waterdemand.dto.request.WaterPlanRequest;
import tn.aquawise.waterdemand.dto.response.WaterPlanResponse;
import tn.aquawise.waterdemand.entity.PlanEvent;
import tn.aquawise.waterdemand.entity.WaterPlan;
import tn.aquawise.waterdemand.messaging.publisher.PlanOutbox;
import tn.aquawise.waterdemand.repository.PlanEventRepository;
import tn.aquawise.waterdemand.repository.WaterPlanRepository;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Unit test of the one-day water plan: MS1 and MS2 are Mockito mocks, there is no database. */
class WaterPlanForecastTest {
    private static final UUID PLOT = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.parse("2026-12-28");
    private static final BigDecimal LAT = new BigDecimal("35.6781");
    private static final BigDecimal LON = new BigDecimal("10.0963");

    private final FarmPlotClient farm = mock(FarmPlotClient.class);
    private final WeatherClient ms2 = mock(WeatherClient.class);
    private final WaterPlanRepository plans = mock(WaterPlanRepository.class);
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private WaterPlanService service;

    @BeforeEach
    void prepare() {
        var events = mock(PlanEventRepository.class);
        when(events.save(any())).thenAnswer(call -> {
            PlanEvent event = call.getArgument(0);
            when(events.findById(event.getEventId())).thenReturn(Optional.of(event));
            return event;
        });
        var outbox = new PlanOutbox(events, rabbit, JsonMapper.builder().build());
        service = new WaterPlanService(farm, new ForecastEt0Service(ms2), plans, outbox,
                new TransactionTemplate(mock(PlatformTransactionManager.class)), new WaterDemandCalculator());
        ownPlot(LAT, LON);
        when(plans.save(any())).thenAnswer(call -> {
            WaterPlan plan = call.getArgument(0);
            plan.setId(UUID.randomUUID());
            return plan;
        });
    }

    @Test
    void usesTheMs2ForecastWhenEt0IsNotGiven() {
        forecast(new WeatherClient.WeatherDay(DAY, new BigDecimal("2.0"), null, "FORECAST"));
        WaterPlanResponse plan = service.create(input(null), "Bearer test");

        assertThat(plan.et0Mm()).isEqualTo(2.0);
        assertThat(plan.et0Source()).isEqualTo("Open-Meteo");
        assertThat(plan.demoWeather()).isFalse();
        assertThat(plan.cropUseM3()).isCloseTo(10.0, within(1e-9)); // 2 mm x Kc 1 x 5000 m2
        assertThat(plan.grossM3()).isCloseTo(12.5, within(1e-9));   // efficiency 0.8
        verify(rabbit).send(eq("aquawise.events"), eq("water.plan.created"), any());
    }

    @Test
    void keepsAManualEt0WithoutCallingMs2() {
        WaterPlanResponse plan = service.create(input(6.0), "Bearer test");
        assertThat(plan.et0Source()).isEqualTo("MANUAL");
        assertThat(plan.cropUseM3()).isCloseTo(30.0, within(1e-9));
        verifyNoInteractions(ms2);
    }

    @Test
    void aStoppedRabbitMqDoesNotLoseThePlan() {
        doThrow(new org.springframework.amqp.AmqpConnectException(new java.net.ConnectException())).when(rabbit).send(any(String.class), any(String.class), any(org.springframework.amqp.core.Message.class));
        assertThat(service.create(input(6.0), "Bearer test").id()).isNotNull();
        verify(plans).save(any());
    }

    @Test
    void neverInventsAMissingEt0() {
        forecast(new WeatherClient.WeatherDay(DAY, null, null, "FORECAST"));
        assertRejected("503");
        forecast(new WeatherClient.WeatherDay(DAY.plusDays(1), new BigDecimal("2.0"), null, "FORECAST"));
        assertRejected("503");
    }

    @Test
    void asksForAnEt0WhenThePlotHasNoCoordinates() {
        ownPlot(null, null);
        assertRejected("409");
        verifyNoInteractions(ms2);
    }

    private void assertRejected(String status) {
        assertThatThrownBy(() -> service.create(input(null), "Bearer test"))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining(status);
        verify(plans, never()).save(any());
        verifyNoInteractions(rabbit);
    }

    private void ownPlot(BigDecimal latitude, BigDecimal longitude) {
        when(farm.checkPlotAccess(PLOT, "Bearer test")).thenReturn(
                new FarmPlotClient.PlotAccess(PLOT, UUID.randomUUID(), "farmer", true, 5000, latitude, longitude));
    }

    private void forecast(WeatherClient.WeatherDay day) {
        when(ms2.getDailyWeather(LAT, LON, DAY.toString(), DAY.toString(), "Bearer test"))
                .thenReturn(new WeatherClient.DailyWeather(LAT, LON, "Open-Meteo", Instant.now(), false, false, List.of(day)));
    }

    private static WaterPlanRequest input(Double et0) {
        return new WaterPlanRequest(PLOT, DAY, et0, 1.0, 0.8);
    }
}
