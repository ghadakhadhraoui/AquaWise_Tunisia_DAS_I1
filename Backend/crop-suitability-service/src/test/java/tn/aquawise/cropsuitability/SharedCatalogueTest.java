package tn.aquawise.cropsuitability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

/** The FAO-56 crops are shared by every farmer: nobody can add a value to them. */
@SpringBootTest(properties = "eureka.client.enabled=false")
class SharedCatalogueTest {
    @Autowired CropController api;
    @Autowired CropRepository crops;
    @Autowired KcRepository stages;

    @Test
    void aFarmerCanExtendAnAddedCropButNotAReferenceCrop() {
        Long tomato = crops.findByCode("TOMATO").orElseThrow().id;
        long before = stages.count();
        var input = new CropController.KcInput("MID", new BigDecimal("9"));
        assertThatThrownBy(() -> api.addStage(tomato, input)).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("403").hasMessageContaining("cannot be changed");
        assertThat(stages.count()).isEqualTo(before);

        Long added = api.createCrop(new CropController.CropInput("Okra", "My own notes")).id();
        assertThat(api.addStage(added, input).kc()).isEqualByComparingTo("9");
    }
}
