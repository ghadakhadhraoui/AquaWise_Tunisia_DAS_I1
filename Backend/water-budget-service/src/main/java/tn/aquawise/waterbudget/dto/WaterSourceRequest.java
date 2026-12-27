package tn.aquawise.waterbudget.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

public record WaterSourceRequest(
        @NotBlank String name,
        @NotBlank String type,
        @NotBlank String region,
        @NotNull @Positive Double capacityM3,
        @NotNull @PositiveOrZero Double currentLevelM3) {

    @Schema(hidden = true)
    @AssertTrue(message = "Le niveau ne doit pas depasser la capacite")
    public boolean isLevelValid() {
        return capacityM3 == null || currentLevelM3 == null || currentLevelM3 <= capacityM3;
    }
}
