package tn.aquawise.waterbudget.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.util.UUID;

/** hasStorage is true when it is absent. A source without storage (a canal turn) has no capacity and no level. */
public record WaterSourceRequest(
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 200) String type,
        @NotBlank @Size(max = 200) String region,
        @Positive Double capacityM3,
        @PositiveOrZero Double currentLevelM3,
        @Schema(description = "Farm of MS1. One source per farm.") UUID farmId,
        @Schema(description = "False for a canal turn: the water cannot be kept.", defaultValue = "true") Boolean hasStorage,
        @Schema(description = "Declared flow in litres per second") @Positive Double flowLps) {

    public boolean storage() { return hasStorage == null || hasStorage; }

    @Schema(hidden = true)
    @AssertTrue(message = "Le niveau ne doit pas depasser la capacite")
    public boolean isLevelValid() {
        return capacityM3 == null || currentLevelM3 == null || currentLevelM3 <= capacityM3;
    }

    @Schema(hidden = true)
    @AssertTrue(message = "Une source sans stockage n'a ni capacite ni niveau")
    public boolean isStorageValid() {
        return storage() || capacityM3 == null && currentLevelM3 == null;
    }
}
