package tn.aquawise.cropsuitability;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false")
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:test;MODE=MySQL",
    "spring.datasource.driverClassName=org.h2.Driver",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "spring.jpa.hibernate.ddl-auto=create",
    "spring.jpa.properties.hibernate.format_sql=false",
    "spring.h2.console.enabled=true"
})
class CropControllerTest {

    @Autowired
    private CropRepository cropRepository;

    @Autowired
    private KcRepository kcRepository;

    @Test
    void testRepositoryCropOperations() {
        var crop = cropRepository.save(new CropProfile("Tomato", "SAMPLE", "A popular vegetable crop"));
        assertThat(crop.id).isNotNull();
        assertThat(crop.name).isEqualTo("Tomato");

        var found = cropRepository.findById(crop.id);
        assertThat(found).isPresent();
        assertThat(found.get().source).isEqualTo("SAMPLE");
    }

    @Test
    void testRepositoryCropSearch() {
        var allBefore = cropRepository.findAll().size();
        cropRepository.save(new CropProfile("WheatTest", "SAMPLE", "Cereal crop"));
        cropRepository.save(new CropProfile("PotatoTest", "SAMPLE", "Root vegetable"));
        cropRepository.save(new CropProfile("LettuceTest", "SAMPLE", "Leafy vegetable"));

        var all = cropRepository.findAll();
        assertThat(all).hasSize(allBefore + 3);
    }

    @Test
    void testRepositoryKcStageOperations() {
        var crop = cropRepository.save(new CropProfile("Corn", "SAMPLE", "Cereal crop"));
        var stage = kcRepository.save(new KcStage(crop.id, "Growth", new BigDecimal("0.75"), 0, 30));

        assertThat(stage.id).isNotNull();
        assertThat(stage.cropId).isEqualTo(crop.id);
        assertThat(stage.stage).isEqualTo("Growth");
        assertThat(stage.kc).isEqualByComparingTo(new BigDecimal("0.75"));
    }

    @Test
    void testRepositoryKcStageByCrop() {
        var crop = cropRepository.save(new CropProfile("Rice", "SAMPLE", "Grain crop"));
        kcRepository.save(new KcStage(crop.id, "Initial", new BigDecimal("0.5"), 0, 15));
        kcRepository.save(new KcStage(crop.id, "Development", new BigDecimal("1.0"), 16, 60));

        var stages = kcRepository.findAllByCropIdOrderByDaysFrom(crop.id);
        assertThat(stages).hasSize(2);
        assertThat(stages.get(0).stage).isEqualTo("Initial");
        assertThat(stages.get(1).stage).isEqualTo("Development");
    }

    @Test
    void testKcCalculation() {
        var stages = List.of(
            new KcStage(1L, "Initial", new BigDecimal("0.3"), 0, 10),
            new KcStage(1L, "Development", new BigDecimal("0.75"), 11, 50),
            new KcStage(1L, "Mid-season", new BigDecimal("1.0"), 51, 90),
            new KcStage(1L, "Late-season", new BigDecimal("0.5"), 91, 120)
        );

        var kc5 = KcCalculation.calculateDailyKc(stages, 5);
        assertThat(kc5).isEqualByComparingTo(new BigDecimal("0.3"));

        var kc30 = KcCalculation.calculateDailyKc(stages, 30);
        assertThat(kc30).isEqualByComparingTo(new BigDecimal("0.75"));

        var kc70 = KcCalculation.calculateDailyKc(stages, 70);
        assertThat(kc70).isEqualByComparingTo(new BigDecimal("1.0"));

        var kc150 = KcCalculation.calculateDailyKc(stages, 150);
        assertThat(kc150).isEqualByComparingTo(new BigDecimal("0.5"));
    }

    @Test
    void testEtCalculation() {
        var et0 = new BigDecimal("6");
        var kc = new BigDecimal("0.75");
        var et = KcCalculation.calculateEt(et0, kc);
        assertThat(et).isEqualByComparingTo(new BigDecimal("4.50"));
    }
}
