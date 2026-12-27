package tn.aquawise.waterdemand;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WaterPlanForecastTest {
    private static final UUID PLOT = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.parse("2026-12-28");
    private static final BigDecimal LAT = new BigDecimal("35.6781");
    private static final BigDecimal LON = new BigDecimal("10.0963");

    private final PlanFarmClient farm = mock(PlanFarmClient.class);
    private final ForecastClient ms2 = mock(ForecastClient.class);
    private final WaterPlanRepository plans = mock(WaterPlanRepository.class);
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private WaterPlanService service;

    @BeforeEach
    void prepare() {
        service = new WaterPlanService(farm, new ForecastEt0(ms2), plans, rabbit, JsonMapper.builder().build());
        ownPlot(LAT, LON);
        when(plans.save(any())).thenAnswer(call -> {
            WaterPlan plan = call.getArgument(0);
            plan.id = UUID.randomUUID();
            return plan;
        });
    }

    @Test
    void usesTheMs2ForecastWhenEt0IsNotGiven() {
        forecast(new ForecastClient.Day(DAY, 2.0));
        WaterPlan plan = service.create(input(null), "Bearer test");

        assertThat(plan.et0Mm).isEqualTo(2.0);
        assertThat(plan.et0Source).isEqualTo("Open-Meteo");
        assertThat(plan.demoWeather).isFalse();
        assertThat(plan.cropUseM3).isCloseTo(10.0, within(1e-9)); // 2 mm x Kc 1 x 5000 m2
        assertThat(plan.grossM3).isCloseTo(12.5, within(1e-9));   // efficiency 0.8
        verify(rabbit).send(eq("aquawise.events"), eq("water.plan.created"), any());
    }

    @Test
    void keepsAManualEt0WithoutCallingMs2() {
        WaterPlan plan = service.create(input(6.0), "Bearer test");
        assertThat(plan.et0Source).isEqualTo("MANUAL");
        assertThat(plan.cropUseM3).isCloseTo(30.0, within(1e-9));
        verifyNoInteractions(ms2);
    }

    @Test
    void neverInventsAMissingEt0() {
        forecast(new ForecastClient.Day(DAY, null));
        assertRejected("503");
        forecast(new ForecastClient.Day(DAY.plusDays(1), 2.0));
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
        when(farm.check(PLOT, "Bearer test")).thenReturn(
                new PlanFarmClient.Access(PLOT, UUID.randomUUID(), "farmer", true, 5000, latitude, longitude));
    }

    private void forecast(ForecastClient.Day day) {
        when(ms2.daily(LAT, LON, DAY.toString(), DAY.toString()))
                .thenReturn(new ForecastClient.Weather("Open-Meteo", false, false, List.of(day)));
    }

    private static WaterPlanService.Input input(Double et0) {
        return new WaterPlanService.Input(PLOT, DAY, et0, 1.0, 0.8);
    }
}
