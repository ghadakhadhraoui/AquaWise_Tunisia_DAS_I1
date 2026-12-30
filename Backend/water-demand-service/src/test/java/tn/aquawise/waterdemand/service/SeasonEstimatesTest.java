package tn.aquawise.waterdemand.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.waterdemand.calculator.WaterDemandCalculator;
import tn.aquawise.waterdemand.client.ms1.FarmPlotClient;
import tn.aquawise.waterdemand.client.ms2.ClimateClient;
import tn.aquawise.waterdemand.client.ms3.CropSuitabilityClient;
import tn.aquawise.waterdemand.dto.request.SeasonEstimateRequest;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;
import tn.aquawise.waterdemand.dto.response.SeasonEstimateResponse;

/** The July 2027 numbers are the example of the MS5 handbook. */
class SeasonEstimatesTest {
    private static final UUID PLANTING = UUID.randomUUID(), PLOT = UUID.randomUUID(), FARM = UUID.randomUUID();
    private final CropSuitabilityClient crops = mock(CropSuitabilityClient.class);
    private final FarmPlotClient farms = mock(FarmPlotClient.class);
    private final ClimateClient climates = mock(ClimateClient.class);
    private final SeasonEstimateService seasons = new SeasonEstimateService(crops, farms, climates, new WaterDemandCalculator());

    @BeforeEach
    void data() {
        when(crops.getPlanting(PLANTING, "t")).thenReturn(new CropSuitabilityClient.PlantingSeason(PLANTING, PLOT, FARM, "TOMATO", "ACTIVE",
            LocalDate.of(2027, 4, 1), LocalDate.of(2027, 8, 10)));
        when(crops.getDailyKc(eq(PLANTING), anyString(), anyString(), eq("t"))).thenAnswer(call -> new CropSuitabilityClient.PlantingKc(
            PLANTING.toString(), PLOT.toString(), FARM.toString(), "TOMATO", 1, "FAO-56",
            LocalDate.parse(call.getArgument(1)).datesUntil(LocalDate.parse(call.<String>getArgument(2)).plusDays(1))
                .map(date -> new CropSuitabilityClient.KcDay(date, "MID", new BigDecimal("1.15"))).toList(), false));
        when(farms.getPlot(PLOT, "t")).thenReturn(plot(new BigDecimal("0.90")));
        List<ClimateClient.Month> months = new ArrayList<>();
        for (int month = 1; month <= 12; month++)
            months.add(new ClimateClient.Month(month, new BigDecimal("175"), new BigDecimal("186"), new BigDecimal("201")));
        when(climates.getHistoricalClimate(any(), any(), eq("t"))).thenReturn(new ClimateClient.Climate("OPEN_METEO", 2017, 2026, null, false, months));
    }

    private SeasonEstimateResponse july(SeasonScenario scenario) {
        return seasons.estimate(new SeasonEstimateRequest(PLANTING, scenario, YearMonth.of(2027, 7), 1), "t");
    }

    @Test
    void julyFollowsTheThreeScenarios() {
        assertThat(july(SeasonScenario.LOW).months().get(0).grossM3()).isCloseTo(new BigDecimal("1118.06"), within(new BigDecimal("0.01")));
        assertThat(july(SeasonScenario.TYPICAL).months().get(0).grossM3()).isCloseTo(new BigDecimal("1188.33"), within(new BigDecimal("0.01")));
        assertThat(july(SeasonScenario.HIGH).months().get(0).grossM3()).isCloseTo(new BigDecimal("1284.17"), within(new BigDecimal("0.01")));
    }

    @Test
    void theLastMonthCountsOnlyTheDaysWithACrop() {
        var months = seasons.estimate(new SeasonEstimateRequest(PLANTING, SeasonScenario.TYPICAL, YearMonth.of(2027, 7), 3), "t").months();
        assertThat(months).hasSize(2);
        assertThat(months.get(1).seasonDays()).isEqualTo(10);
        assertThat(months.get(1).et0Mm()).isEqualByComparingTo("60");
    }

    @Test
    void unknownEfficiencyKeepsTheGrossVolumeUnknown() {
        when(farms.getPlot(PLOT, "t")).thenReturn(plot(null));
        assertThat(july(SeasonScenario.TYPICAL).months().get(0).grossM3()).isNull();
    }

    @Test
    void monthsOutsideTheSeasonAreRefused() {
        assertThatThrownBy(() -> seasons.estimate(new SeasonEstimateRequest(PLANTING, SeasonScenario.LOW, YearMonth.of(2027, 12), 2), "t"))
            .isInstanceOf(ResponseStatusException.class).hasMessageContaining("422");
    }

    private static FarmPlotClient.PlotDetails plot(BigDecimal efficiency) {
        return new FarmPlotClient.PlotDetails(PLOT.toString(), FARM.toString(), new BigDecimal("5000"),
            new BigDecimal("35.68"), new BigDecimal("10.10"), "DRIP", efficiency,
            efficiency == null ? "UNKNOWN" : "DECLARED", false);
    }
}
