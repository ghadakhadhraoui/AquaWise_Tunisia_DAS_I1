package tn.aquawise.cropsuitability;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** For MS4 only: the Gateway has no route to /internal. */
@Hidden
@RestController
@RequestMapping("/internal/plantings/{id}")
class InternalPlantingController {
    private final PlantingRepository plantings;
    private final CropRepository crops;

    InternalPlantingController(PlantingRepository plantings, CropRepository crops) { this.plantings = plantings; this.crops = crops; }

    record Season(UUID plantingId, UUID plotId, UUID farmId, String cropCode, String status, LocalDate firstDay, LocalDate lastDay) { }
    record DailyKc(UUID plantingId, UUID plotId, UUID farmId, String cropCode, Integer profileVersion, String source, List<CropSeason.Day> days) { }

    @GetMapping
    Season season(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        var planting = CropController.owned(plantings, id, jwt);
        var crop = profile(planting);
        return new Season(id, planting.plotId, planting.farmId, crop.code, planting.status, planting.plantedOn, CropSeason.lastDay(crop, planting.plantedOn));
    }

    @GetMapping("/kc")
    DailyKc kc(@PathVariable UUID id, @RequestParam LocalDate from, @RequestParam LocalDate to, @AuthenticationPrincipal Jwt jwt) {
        var planting = CropController.owned(plantings, id, jwt);
        if (from.isAfter(to) || from.plusDays(400).isBefore(to))
            throw CropController.error(HttpStatus.BAD_REQUEST, "'from' must not be after 'to', for at most 400 days");
        var crop = profile(planting);
        if (!"ACTIVE".equals(planting.status)) throw CropController.error(HttpStatus.UNPROCESSABLE_CONTENT, "PLANTING_CLOSED: this planting is " + planting.status);
        var days = from.datesUntil(to.plusDays(1)).map(date -> CropSeason.day(crop, planting.plantedOn, date)).toList();
        if (days.stream().anyMatch(Objects::isNull))
            throw CropController.error(HttpStatus.UNPROCESSABLE_CONTENT, "DATE_OUTSIDE_SEASON: the season goes from " + planting.plantedOn
                    + " to " + CropSeason.lastDay(crop, planting.plantedOn));
        return new DailyKc(id, planting.plotId, planting.farmId, crop.code, crop.version, crop.sourceStages + " and " + crop.sourceKc, days);
    }

    private CropProfile profile(Planting planting) {
        var crop = crops.findById(planting.cropId).orElseThrow(() -> CropController.error(HttpStatus.NOT_FOUND, "Crop not found"));
        if (!CropSeason.hasSeason(crop)) throw CropController.error(HttpStatus.UNPROCESSABLE_CONTENT, "KC_PROFILE_MISSING: this crop has no season data");
        return crop;
    }
}
