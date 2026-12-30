package tn.aquawise.waterdemand.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.aquawise.waterdemand.calculator.WaterDemandCalculator;
import tn.aquawise.waterdemand.client.ms1.FarmPlotClient;
import tn.aquawise.waterdemand.client.ms2.ClimateClient;
import tn.aquawise.waterdemand.client.ms3.CropSuitabilityClient;
import tn.aquawise.waterdemand.client.ms3.CropSuitabilityClient.KcDay;
import tn.aquawise.waterdemand.dto.request.SeasonEstimateRequest;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;
import tn.aquawise.waterdemand.dto.response.SeasonEstimateResponse;
import tn.aquawise.waterdemand.exception.SeasonDataException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A missing, duplicate or inconsistent answer of MS3, MS1 or MS2 stops the calculation: no value is invented. */
class SeasonInputChecksTest {
    private static final UUID PLANTING = UUID.randomUUID(), PLOT = UUID.randomUUID(), FARM = UUID.randomUUID();
    private static final LocalDate FIRST = LocalDate.of(2027, 7, 1), LAST = LocalDate.of(2027, 7, 31);
    private static final Instant COMPUTED = Instant.parse("2026-12-30T01:51:11Z");

    private final CropSuitabilityClient crops = mock(CropSuitabilityClient.class);
    private final FarmPlotClient farms = mock(FarmPlotClient.class);
    private final ClimateClient climates = mock(ClimateClient.class);
    private final SeasonEstimateService seasons =
            new SeasonEstimateService(crops, farms, climates, new WaterDemandCalculator());

    private List<KcDay> kc;
    private List<ClimateClient.Month> months;

    @BeforeEach
    void completeAnswers() {
        when(crops.getPlanting(any(), anyString())).thenReturn(new CropSuitabilityClient.PlantingSeason(PLANTING, PLOT,
                FARM, "TOMATO", "ACTIVE", LocalDate.of(2027, 4, 1), LAST));
        kc = new ArrayList<>(FIRST.datesUntil(LAST.plusDays(1)).map(date -> new KcDay(date, "MID", decimal("1.15"))).toList());
        months = new ArrayList<>(List.of(new ClimateClient.Month(7, decimal("175"), decimal("186"), decimal("201"))));
        kc(PLANTING, "TOMATO", null);
        plot(PLOT, "5000", "0.9", "DECLARED", null);
        climate("Open-Meteo archive", 2016, 2025, COMPUTED, false);
    }

    @Test
    void completeAnswersAreAccepted() {
        assertThat(july().months()).singleElement().satisfies(month -> {
            assertThat(month.seasonDays()).isEqualTo(31);
            assertThat(month.cropUseM3()).isEqualByComparingTo("1069.5");
        });
    }

    @Test
    void everyMissingKcDayIsNamed() {
        kc.remove(4);
        kc.set(0, new KcDay(FIRST, "MID", null));
        assertThat(refused()).satisfies(code("KC_MISSING", "kc 2027-07-01", "kc 2027-07-05"));
        kc.clear();
        assertThat(refused().missing()).hasSize(31);
    }

    @Test
    void aDuplicateKcDayIsRefusedEvenWithTheSameValue() {
        kc.add(kc.get(9));
        assertThat(refused()).satisfies(code("KC_DUPLICATE_DATE", "kc 2027-07-10"));
    }

    @Test
    void kcOutsideThePeriodOrNegativeIsRefused() {
        kc.add(new KcDay(LAST.plusDays(1), "LATE", decimal("0.8")));
        assertThat(refused()).satisfies(code("KC_INVALID_DATA", "kc 2027-08-01"));
        kc.remove(31);
        kc.set(2, new KcDay(FIRST.plusDays(2), "MID", decimal("-1")));
        assertThat(refused()).satisfies(code("KC_INVALID_DATA", "kc 2027-07-03"));
    }

    @Test
    void kcOfAnotherPlantingOrCropIsRefused() {
        kc(UUID.randomUUID(), "TOMATO", null);
        assertThat(refused().code()).isEqualTo("KC_INVALID_DATA");
        kc(PLANTING, "CARROT", null);
        assertThat(refused().code()).isEqualTo("KC_INVALID_DATA");
    }

    @Test
    void demoDataOfAnyProviderMarksTheResult() {
        assertThat(july().demoData()).isFalse();
        kc(PLANTING, "TOMATO", true);
        assertThat(july().demoData()).isTrue();
        kc(PLANTING, "TOMATO", false);
        plot(PLOT, "5000", "0.9", "DECLARED", true);
        assertThat(july().demoData()).isTrue();
        plot(PLOT, "5000", "0.9", "DECLARED", false);
        climate("Open-Meteo archive", 2016, 2025, COMPUTED, true);
        assertThat(july().demoData()).isTrue();
    }

    @Test
    void climateWithoutItsSourceItsYearsOrItsDemoLabelIsRefused() {
        climate(" ", 2016, 2025, COMPUTED, false);
        assertThat(refused().code()).isEqualTo("CLIMATE_DATA_MISSING");
        climate("Open-Meteo archive", null, 2025, COMPUTED, false);
        assertThat(refused().code()).isEqualTo("CLIMATE_DATA_MISSING");
        climate("Open-Meteo archive", 2016, 2025, COMPUTED, null);
        assertThat(refused().code()).isEqualTo("CLIMATE_DATA_MISSING");
        climate("Open-Meteo archive", 2025, 2016, COMPUTED, false);
        assertThat(refused().code()).isEqualTo("CLIMATE_INVALID_DATA");
    }

    @Test
    void climateWithADuplicateMonthOrANegativeTotalIsRefused() {
        months.add(months.get(0));
        assertThat(refused().code()).isEqualTo("CLIMATE_INVALID_DATA");
        months.clear();
        months.add(new ClimateClient.Month(7, decimal("-1"), decimal("186"), decimal("201")));
        assertThat(refused().code()).isEqualTo("CLIMATE_INVALID_DATA");
    }

    @Test
    void aMonthWithoutPastEt0IsRefused() {
        months.set(0, new ClimateClient.Month(7, decimal("175"), null, decimal("201")));
        assertThat(refused()).satisfies(code("ET0_MISSING", "et0 TYPICAL 2027-07"));
        months.clear();
        assertThat(refused().code()).isEqualTo("ET0_MISSING");
    }

    @Test
    void anInvalidPlotIsRefusedButAnUnknownEfficiencyIsNot() {
        plot(UUID.randomUUID(), "5000", "0.9", "DECLARED", null);
        assertThat(refused().code()).isEqualTo("PLOT_INVALID_DATA");
        plot(PLOT, null, "0.9", "DECLARED", null);
        assertThat(refused().code()).isEqualTo("PLOT_DATA_MISSING");
        for (String wrong : List.of("0", "1.01", "-0.5")) {
            plot(PLOT, "5000", wrong, "DECLARED", null);
            assertThat(refused()).satisfies(code("PLOT_INVALID_DATA", "efficiencyFraction"));
        }
        plot(PLOT, "5000", null, "DECLARED", null);
        assertThat(refused()).satisfies(code("PLOT_INVALID_DATA", "efficiencyKind"));

        plot(PLOT, "5000", null, "UNKNOWN", null);
        assertThat(july().months().get(0).grossM3()).isNull();
        assertThat(july().months().get(0).cropUseM3()).isEqualByComparingTo("1069.5");
    }

    private SeasonEstimateResponse july() {
        return seasons.estimate(new SeasonEstimateRequest(PLANTING, SeasonScenario.TYPICAL, YearMonth.of(2027, 7), 1), "t");
    }

    private SeasonDataException refused() {
        var error = catchThrowableOfType(SeasonDataException.class, this::july);
        assertThat(error).isNotNull();
        assertThat(error.getStatusCode().value()).isEqualTo(422);
        return error;
    }

    private static java.util.function.Consumer<SeasonDataException> code(String code, String... missing) {
        return error -> {
            assertThat(error.code()).isEqualTo(code);
            assertThat(error.missing()).containsExactly(missing);
        };
    }

    private void kc(UUID planting, String crop, Boolean demo) {
        when(crops.getDailyKc(any(), anyString(), anyString(), anyString())).thenReturn(new CropSuitabilityClient.PlantingKc(
                planting.toString(), PLOT.toString(), FARM.toString(), crop, 1, "FAO-56", kc, demo));
    }

    private void plot(UUID id, String area, String efficiency, String kind, Boolean demo) {
        when(farms.getPlot(any(), anyString())).thenReturn(new FarmPlotClient.PlotDetails(id.toString(), FARM.toString(),
                decimal(area), decimal("35.68"), decimal("10.10"), "DRIP", decimal(efficiency), kind, demo));
    }

    private void climate(String provider, Integer from, Integer to, Instant computedAt, Boolean demo) {
        when(climates.getHistoricalClimate(any(), any(), anyString()))
                .thenReturn(new ClimateClient.Climate(provider, from, to, computedAt, demo, months));
    }

    private static BigDecimal decimal(String value) { return value == null ? null : new BigDecimal(value); }
}
