package tn.aquawise.waterdemand;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;

/** The July 2027 numbers are the example of the MS5 handbook. */
class SeasonEstimatesTest {
    private static final UUID PLANTING = UUID.randomUUID(), PLOT = UUID.randomUUID(), FARM = UUID.randomUUID();
    private final SeasonCropClient crops = mock(SeasonCropClient.class);
    private final SeasonFarmClient farms = mock(SeasonFarmClient.class);
    private final SeasonClimateClient climates = mock(SeasonClimateClient.class);
    private final SeasonEstimates seasons = new SeasonEstimates(crops, farms, climates);

    @BeforeEach
    void data() {
        when(crops.season(PLANTING, "t")).thenReturn(new SeasonCropClient.Season(PLANTING, PLOT, FARM, "TOMATO", "ACTIVE",
            LocalDate.of(2027, 4, 1), LocalDate.of(2027, 8, 10)));
        when(crops.kc(eq(PLANTING), anyString(), anyString(), eq("t"))).thenAnswer(call -> new SeasonCropClient.DailyKc(
            LocalDate.parse(call.getArgument(1)).datesUntil(LocalDate.parse(call.<String>getArgument(2)).plusDays(1))
                .map(date -> new SeasonCropClient.Day(date, new BigDecimal("1.15"))).toList()));
        when(farms.plot(PLOT, "t")).thenReturn(new SeasonFarmClient.Plot(new BigDecimal("5000"), new BigDecimal("0.90"),
            new BigDecimal("35.68"), new BigDecimal("10.10")));
        List<SeasonClimateClient.Month> months = new ArrayList<>();
        for (int month = 1; month <= 12; month++)
            months.add(new SeasonClimateClient.Month(month, new BigDecimal("175"), new BigDecimal("186"), new BigDecimal("201")));
        when(climates.climate(any(), any(), eq("t"))).thenReturn(new SeasonClimateClient.Climate("OPEN_METEO", 2017, 2026, false, months));
    }

    private SeasonEstimates.Estimate july(SeasonEstimates.Scenario scenario) {
        return seasons.estimate(new SeasonEstimates.Request(PLANTING, scenario, YearMonth.of(2027, 7), 1), "t");
    }

    @Test
    void julyFollowsTheThreeScenarios() {
        assertThat(july(SeasonEstimates.Scenario.LOW).months().get(0).grossM3()).isCloseTo(new BigDecimal("1118.06"), within(new BigDecimal("0.01")));
        assertThat(july(SeasonEstimates.Scenario.TYPICAL).months().get(0).grossM3()).isCloseTo(new BigDecimal("1188.33"), within(new BigDecimal("0.01")));
        assertThat(july(SeasonEstimates.Scenario.HIGH).months().get(0).grossM3()).isCloseTo(new BigDecimal("1284.17"), within(new BigDecimal("0.01")));
    }

    @Test
    void theLastMonthCountsOnlyTheDaysWithACrop() {
        var months = seasons.estimate(new SeasonEstimates.Request(PLANTING, SeasonEstimates.Scenario.TYPICAL, YearMonth.of(2027, 7), 3), "t").months();
        assertThat(months).hasSize(2);
        assertThat(months.get(1).seasonDays()).isEqualTo(10);
        assertThat(months.get(1).et0Mm()).isEqualByComparingTo("60");
    }

    @Test
    void unknownEfficiencyKeepsTheGrossVolumeUnknown() {
        when(farms.plot(PLOT, "t")).thenReturn(new SeasonFarmClient.Plot(new BigDecimal("5000"), null, new BigDecimal("35.68"), new BigDecimal("10.10")));
        assertThat(july(SeasonEstimates.Scenario.TYPICAL).months().get(0).grossM3()).isNull();
    }

    @Test
    void monthsOutsideTheSeasonAreRefused() {
        assertThatThrownBy(() -> seasons.estimate(new SeasonEstimates.Request(PLANTING, SeasonEstimates.Scenario.LOW, YearMonth.of(2027, 12), 2), "t"))
            .isInstanceOf(ResponseStatusException.class).hasMessageContaining("422");
    }
}
