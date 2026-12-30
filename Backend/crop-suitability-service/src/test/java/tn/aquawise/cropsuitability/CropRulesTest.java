package tn.aquawise.cropsuitability;

import feign.FeignException;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** The numbers and rules of the MS3 handbook, with fake MS1 and MS2. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.datasource.url=jdbc:h2:mem:crop-rules;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"})
class CropRulesTest {
    private static final LocalDate PLANTED = LocalDate.parse("2027-04-20");
    private static final Jwt AHMED = user("ahmed"), SALMA = user("salma");

    @MockitoBean CropFarmClient ms1;
    @MockitoBean CropEnvironmentClient ms2;
    @Autowired CropController api;
    @Autowired InternalPlantingController internal;
    @Autowired CropRepository crops;
    @Autowired PlantingRepository plantings;
    private CropProfile tomato, pepper;
    private UUID plot;

    private static Jwt user(String name) { return Jwt.withTokenValue(name).header("alg", "none").subject(name).build(); }

    @BeforeEach
    void prepare() {
        tomato = crops.findByCode("TOMATO").orElseThrow();
        pepper = crops.findByCode("BELL_PEPPER").orElseThrow();
        plot = UUID.randomUUID();
        when(ms1.ownedPlot(plot)).thenReturn(Map.of("plotId", plot.toString(), "farmId", UUID.randomUUID().toString(),
                "latitude", 35.68, "longitude", 10.10, "archived", false));
        // Typical months: 17 C in April, 21, 26, 29, 29, 25 ...
        var typical = List.of(11, 12, 14, 17, 21, 26, 29, 29, 25, 21, 16, 12);
        when(ms2.climate(any(), any())).thenReturn(new CropEnvironmentClient.Climate("Open-Meteo archive", 2016, 2025,
                IntStream.rangeClosed(1, 12).mapToObj(m -> new CropEnvironmentClient.Month(m, BigDecimal.valueOf(typical.get(m - 1)))).toList()));
        soil(null);
    }

    private void soil(String ph) {
        when(ms2.environment(any())).thenReturn(new CropEnvironmentClient.Environment(
                new CropEnvironmentClient.Soil(ph == null ? null : new BigDecimal(ph), "test dataset")));
    }

    @Test
    void theFourKcPointsOfTheHandbook() {
        for (var point : Map.of(10, "0.60", 50, "0.875", 77, "1.15", 130, "0.975", 1, "0.60", 145, "0.80").entrySet())
            assertThat(CropSeason.day(tomato, PLANTED, PLANTED.plusDays(point.getKey() - 1)).kc()).as("day " + point.getKey())
                    .isEqualByComparingTo(point.getValue());
        assertThat(CropSeason.day(tomato, PLANTED, PLANTED.plusDays(145))).isNull();
        assertThat(CropSeason.day(tomato, PLANTED, PLANTED.minusDays(1))).isNull();
    }

    @Test
    void theSeedIsNotAddedTwice() {
        long before = crops.count();
        new CropSeed(crops, mock(KcRepository.class)).run(null);
        assertThat(crops.count()).isEqualTo(before);
        assertThat(api.catalogue()).filteredOn(crop -> "TOMATO".equals(crop.code())).singleElement()
                .satisfies(crop -> { assertThat(crop.seasonDays()).isEqualTo(145); assertThat(crop.kcStages()).hasSize(3); });
    }

    @Test
    void favourableConditionsAndNewSchedules() {
        soil("6.5");
        when(ms2.climate(any(),any())).thenReturn(new CropEnvironmentClient.Climate("controlled test", 2016, 2025,
                IntStream.rangeClosed(1,12).mapToObj(m -> new CropEnvironmentClient.Month(m, BigDecimal.valueOf(24))).toList()));
        assertThat(results(tomato, PLANTED)).containsExactly("PASS","PASS","PASS");
        for (var item : Map.of("CARROT",150,"LETTUCE",75,"CELERY",125).entrySet()) {
            var profile = crops.findByCode(item.getKey()).orElseThrow();
            assertThat(CropSeason.day(profile,PLANTED,PLANTED.plusDays(item.getValue()-1))).isNotNull();
            assertThat(CropSeason.day(profile,PLANTED,PLANTED.plusDays(item.getValue()))).isNull();
        }
    }

    @Test
    void explainsTheThreeChecks() {
        soil("8.1");
        var answer = api.assess(new CropController.AssessInput(plot, tomato.id, PLANTED), AHMED);
        assertThat(answer.checks()).extracting(check -> check.name + "=" + check.result)
                .containsExactly("PLANTING_WINDOW=PASS", "SEASON_TEMPERATURE=WARNING", "SOIL_PH=WARNING");
        assertThat(answer.checks().get(1).reason).contains("April 17", "July 29", "All months are inside the wide range");
        assertThat(answer.checks().get(2).reason).contains("8.1", "Global table");
        assertThat(api.assessments(plot, AHMED)).singleElement().satisfies(saved -> assertThat(saved.checks()).hasSize(3));
        assertThat(api.assessments(plot, SALMA)).isEmpty();
        assertThat(answer.toString()).doesNotContainIgnoringCase("best crop").doesNotContain("FAIL").doesNotContainIgnoringCase("score");
    }

    @Test
    void missingDataIsUnknownAndNeverAssumed() {
        assertThat(results(tomato, PLANTED)).containsExactly("PASS", "WARNING", "UNKNOWN");
        assertThat(results(pepper, PLANTED)).containsExactly("PASS", "UNKNOWN", "UNKNOWN");
        assertThat(results(tomato, LocalDate.parse("2027-11-20")).get(0)).isEqualTo("WARNING");
        when(ms2.climate(any(), any())).thenThrow(mock(FeignException.class));
        when(ms2.environment(any())).thenThrow(mock(FeignException.class));
        assertThat(results(tomato, PLANTED)).containsExactly("PASS", "UNKNOWN", "UNKNOWN");
    }

    private List<String> results(CropProfile crop, LocalDate date) {
        return api.assess(new CropController.AssessInput(plot, crop.id, date), AHMED).checks().stream().map(check -> check.result).toList();
    }

    @Test
    void oneActivePlantingPerPlotAndItOnlyGoesForward() {
        var planting = api.planting(new CropController.PlantInput(plot, tomato.id, PLANTED), AHMED);
        assertThat(planting.status).isEqualTo("ACTIVE");
        assertRejected("409", () -> api.planting(new CropController.PlantInput(plot, pepper.id, PLANTED), AHMED));
        assertRejected("403", () -> api.close(planting.publicId, new CropController.StatusInput("HARVESTED"), SALMA));
        assertThat(api.close(planting.publicId, new CropController.StatusInput("HARVESTED"), AHMED).status).isEqualTo("HARVESTED");
        assertRejected("409", () -> api.close(planting.publicId, new CropController.StatusInput("ABANDONED"), AHMED));
        assertThat(api.planting(new CropController.PlantInput(plot, pepper.id, PLANTED), AHMED).status).isEqualTo("ACTIVE");
        assertThat(api.plantingsOf(plot, AHMED)).hasSize(2);
    }

    @Test
    void ms1DownOrAnArchivedPlotSavesNothing() {
        when(ms1.ownedPlot(plot)).thenReturn(Map.of("plotId", plot.toString(), "archived", true));
        assertRejected("409", () -> api.planting(new CropController.PlantInput(plot, tomato.id, PLANTED), AHMED));
        when(ms1.ownedPlot(plot)).thenThrow(mock(FeignException.class));
        assertThatThrownBy(() -> api.planting(new CropController.PlantInput(plot, tomato.id, PLANTED), AHMED)).isInstanceOf(FeignException.class);
        assertThatThrownBy(() -> api.plantingsOf(plot, AHMED)).isInstanceOf(FeignException.class);
        assertThat(plantings.findAllByPlotIdAndOwnerSubOrderByPlantedOnDesc(plot, AHMED.getSubject())).isEmpty();
    }

    @Test
    void givesMs4OneKcPerDay() {
        var planting = api.planting(new CropController.PlantInput(plot, tomato.id, PLANTED), AHMED);
        LocalDate july5 = LocalDate.parse("2027-07-05");
        var week = internal.kc(planting.publicId, july5, july5.plusDays(6), AHMED);
        assertThat(week.days()).hasSize(7).allSatisfy(day -> assertThat(day.kc()).isEqualByComparingTo("1.15"));
        assertThat(week.days().get(0).dayIndex()).isEqualTo(77);
        assertThat(week.plotId()).isEqualTo(plot);
        assertThat(internal.season(planting.publicId, AHMED).lastDay()).isEqualTo("2027-09-11");
        assertRejected("403", () -> internal.kc(planting.publicId, july5, july5, SALMA));
        assertRejected("404", () -> internal.kc(UUID.randomUUID(), july5, july5, AHMED));
        assertRejected("422", () -> internal.kc(planting.publicId, july5, LocalDate.parse("2027-09-12"), AHMED));
        var hand = crops.save(new CropProfile("Hand made " + UUID.randomUUID(), "my notes"));
        when(ms1.ownedPlot(any())).thenReturn(Map.of("archived", false));
        var other = api.planting(new CropController.PlantInput(UUID.randomUUID(), hand.id, PLANTED), AHMED);
        assertRejected("422", () -> internal.kc(other.publicId, july5, july5, AHMED));
    }

    private static void assertRejected(String status, org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(ResponseStatusException.class).hasMessageContaining(status);
    }
    @Test
    void searchAndDailyCoefficientUseTheSharedSeasonAndOwnedActivePlanting() {
        var page = api.search("tomato", 0, 20);
        assertThat(page.getContent()).extracting(CropController.CropView::id).contains(tomato.id);
        assertThat(api.stages(tomato.id)).isEqualTo(api.detail(tomato.id).kcStages());
        var today = LocalDate.now(java.time.ZoneId.of("Africa/Tunis"));
        var p = api.planting(new CropController.PlantInput(plot, tomato.id, today), AHMED);
        var daily = api.dailyKc(plot, AHMED);
        assertThat(daily.kc()).isEqualByComparingTo(tomato.kcIni);
        assertThat(api.current(plot, BigDecimal.TEN, AHMED).get("et")).isEqualTo(daily.kc().multiply(BigDecimal.TEN));
        assertThatThrownBy(() -> api.dailyKc(plot, SALMA)).isInstanceOf(ResponseStatusException.class);
        api.close(p.publicId, new CropController.StatusInput("HARVESTED"), AHMED);
        assertThatThrownBy(() -> api.dailyKc(plot, AHMED)).isInstanceOf(ResponseStatusException.class);
    }
}
