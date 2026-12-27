package tn.aquawise.cropsuitability;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import feign.RequestInterceptor;
import feign.FeignException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

// ============================================
// FEIGN CLIENT FOR MS1 (Farm-Plot Service)
// ============================================
@FeignClient(name = "ms1-farm-plot")
interface CropFarmClient {
    @GetMapping("/internal/plots/{id}/access")
    Map<String, Object> ownedPlot(@PathVariable("id") UUID id);
}

// ============================================
// FEIGN AUTHENTICATION CONFIGURATION
// ============================================
@org.springframework.context.annotation.Configuration
class CropFeignAuth {
    @org.springframework.context.annotation.Bean
    RequestInterceptor forwardAuthorization() {
        return template -> {
            var attrs = RequestContextHolder.getRequestAttributes();
            if (attrs instanceof ServletRequestAttributes sa) {
                String auth = sa.getRequest().getHeader("Authorization");
                if (auth != null) {
                    template.header("Authorization", auth);
                }
            }
        };
    }
}

// ============================================
// ENTITIES
// ============================================
@Entity
@Table(name = "crop_profiles")
class CropProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, unique = true)
    String name;

    @Column(nullable = false)
    String source;

    @Column(length = 1000)
    String description;

    protected CropProfile() {}

    CropProfile(String name, String source, String description) {
        this.name = name;
        this.source = source;
        this.description = description;
    }
}

@Entity
@Table(name = "kc_stages", uniqueConstraints = @UniqueConstraint(columnNames = {"crop_id", "stage"}))
class KcStage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false)
    Long cropId;

    @Column(nullable = false)
    String stage;

    @Column(nullable = false, precision = 6, scale = 3)
    BigDecimal kc;

    @Column(nullable = false)
    Integer daysFrom = 0;

    @Column(nullable = false)
    Integer daysTo = 0;

    protected KcStage() {}

    KcStage(Long cropId, String stage, BigDecimal kc, Integer daysFrom, Integer daysTo) {
        this.cropId = cropId;
        this.stage = stage;
        this.kc = kc;
        this.daysFrom = daysFrom != null ? daysFrom : 0;
        this.daysTo = daysTo != null ? daysTo : 0;
    }
}

@Entity
@Table(name = "crop_assessments")
class CropAssessment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false)
    Long cropId;

    @Column(nullable = false)
    UUID plotId;

    @Column(nullable = false)
    String ownerSub;

    @Column(nullable = false)
    String status;

    @Column(nullable = false, length = 1000)
    String reason;

    @Column(nullable = false, updatable = false)
    LocalDate assessedOn = LocalDate.now();

    protected CropAssessment() {}

    CropAssessment(Long cropId, UUID plotId, String ownerSub, String status, String reason) {
        this.cropId = cropId;
        this.plotId = plotId;
        this.ownerSub = ownerSub;
        this.status = status;
        this.reason = reason;
        this.assessedOn = LocalDate.now();
    }
}

@Entity
@Table(name = "plantings")
@com.fasterxml.jackson.annotation.JsonAutoDetect(fieldVisibility = com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility.ANY)
class Planting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false)
    UUID plotId;

    @Column(nullable = false)
    Long cropId;

    @Column(nullable = false)
    String ownerSub;

    @Column(nullable = false)
    LocalDate plantedOn;

    @Column
    LocalDate harvestedOn;

    protected Planting() {}

    Planting(UUID plotId, Long cropId, String ownerSub, LocalDate plantedOn) {
        this.plotId = plotId;
        this.cropId = cropId;
        this.ownerSub = ownerSub;
        this.plantedOn = plantedOn;
    }
}

// ============================================
// REPOSITORIES
// ============================================
interface CropRepository extends JpaRepository<CropProfile, Long> {
    Optional<CropProfile> findByName(String name);
    Page<CropProfile> findByNameContainingIgnoreCase(String name, Pageable pageable);
}

interface KcRepository extends JpaRepository<KcStage, Long> {
    List<KcStage> findAllByCropIdOrderByDaysFrom(Long cropId);
    Optional<KcStage> findByCropIdAndStageIgnoreCase(Long cropId, String stage);
    List<KcStage> findAllByCropId(Long cropId);
}

interface AssessmentRepository extends JpaRepository<CropAssessment, Long> {
    List<CropAssessment> findAllByPlotIdAndOwnerSubOrderByIdDesc(UUID plotId, String ownerSub);
}

interface PlantingRepository extends JpaRepository<Planting, Long> {
    List<Planting> findAllByPlotIdAndOwnerSubOrderByPlantedOnDesc(UUID plotId, String ownerSub);
    Optional<Planting> findFirstByPlotIdAndOwnerSubAndHarvestedOnIsNullOrderByPlantedOnDesc(UUID plotId, String ownerSub);
    Optional<Planting> findFirstByPlotIdAndOwnerSubOrderByPlantedOnDesc(UUID plotId, String ownerSub);
}

// ============================================
// BUSINESS LOGIC: SUITABILITY & KC CALCULATION
// ============================================
record SuitabilityResult(String status, String reason) {}

final class SuitabilityRules {
    private SuitabilityRules() {}

    static SuitabilityResult assess(boolean verifiedRuleset, boolean completeEvidence) {
        if (!verifiedRuleset) {
            return new SuitabilityResult("UNKNOWN", "A verified crop-suitability rule set is not configured; no scientific suitability claim is made.");
        }
        if (!completeEvidence) {
            return new SuitabilityResult("UNKNOWN", "Required environmental and planting evidence is incomplete.");
        }
        return new SuitabilityResult("WARNING", "Rules are marked verified, but no crop-specific assessment result was supplied.");
    }
}

final class KcCalculation {
    private KcCalculation() {}

    static BigDecimal calculateDailyKc(List<KcStage> stages, int daysSincePlanting) {
        for (KcStage stage : stages) {
            if (daysSincePlanting >= stage.daysFrom && daysSincePlanting <= stage.daysTo) {
                return stage.kc;
            }
        }
        if (!stages.isEmpty()) {
            return stages.get(stages.size() - 1).kc;
        }
        return BigDecimal.ZERO;
    }

    static BigDecimal calculateEt(BigDecimal et0, BigDecimal kc) {
        if (et0 == null || kc == null) return BigDecimal.ZERO;
        return et0.multiply(kc).setScale(2, RoundingMode.HALF_UP);
    }
}

// ============================================
// API RECORDS (INPUT/OUTPUT)
// ============================================
record CropInput(@NotBlank String name, @NotNull String source, String description) {}

record KcInput(
    @NotBlank String stage,
    @NotNull @DecimalMin("0") BigDecimal kc,
    Integer daysFrom,
    Integer daysTo
) {}

record AssessInput(@NotNull UUID plotId, @NotNull Long cropId) {}

record PlantInput(@NotNull UUID plotId, @NotNull Long cropId, @NotNull LocalDate plantedOn) {}

record KcView(Long id, Long cropId, String stage, BigDecimal kc, Integer daysFrom, Integer daysTo) {}

record CropView(Long id, String name, String source, String description, List<KcView> kcStages) {}

record AssessmentView(Long id, Long cropId, UUID plotId, String status, String reason, LocalDate assessedOn) {}

record PlantingView(Long id, UUID plotId, Long cropId, LocalDate plantedOn, LocalDate harvestedOn) {}

record ActiveCropView(
    UUID plotId,
    Long cropId,
    String cropName,
    LocalDate plantedOn,
    Integer daysSincePlanting,
    String currentStage,
    BigDecimal kc,
    BigDecimal et0,
    BigDecimal et,
    String source
) {}

record DailyKcView(
    UUID plotId,
    Long cropId,
    String cropName,
    LocalDate plantedOn,
    Integer daysSincePlanting,
    String stage,
    BigDecimal kc
) {}

// ============================================
// REST CONTROLLER
// ============================================
@io.swagger.v3.oas.annotations.tags.Tag(name = "Crop Suitability", description = "Catalogue, Kc stages, assessments, and plantings")
@io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Validation error"),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Unauthorized"),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Not found"),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "MS1 unavailable"),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Server error")
})
@RestController
@RequestMapping("/api/v1")
class CropController {
    private final CropRepository crops;
    private final KcRepository kc;
    private final AssessmentRepository assessments;
    private final PlantingRepository plantings;
    private final CropFarmClient farm;

    CropController(CropRepository crops, KcRepository kc, AssessmentRepository assessments,
                   PlantingRepository plantings, CropFarmClient farm) {
        this.crops = crops;
        this.kc = kc;
        this.assessments = assessments;
        this.plantings = plantings;
        this.farm = farm;
    }

    @ExceptionHandler(FeignException.class)
    org.springframework.http.ResponseEntity<Map<String, String>> handleFeignException(FeignException e) {
        int status = switch (e.status()) {
            case 401, 403, 404 -> e.status();
            default -> 503;
        };
        return org.springframework.http.ResponseEntity.status(status)
            .body(Map.of("error", e.getMessage()));
    }

    private static KcView kcView(KcStage row) {
        return new KcView(row.id, row.cropId, row.stage, row.kc, row.daysFrom, row.daysTo);
    }

    private static CropView cropView(CropProfile crop, List<KcView> stages) {
        return new CropView(crop.id, crop.name, crop.source, crop.description, stages);
    }

    // ==================== CROP CATALOGUE ====================
    @GetMapping("/crops")
    List<CropView> catalogue() {
        return crops.findAll().stream()
            .map(c -> cropView(c, kc.findAllByCropIdOrderByDaysFrom(c.id).stream()
                .map(CropController::kcView).toList()))
            .toList();
    }

    @GetMapping("/crops/search")
    Page<CropView> searchCrops(@RequestParam(defaultValue = "") String query, Pageable pageable) {
        return crops.findByNameContainingIgnoreCase(query, pageable)
            .map(c -> cropView(c, kc.findAllByCropIdOrderByDaysFrom(c.id).stream()
                .map(CropController::kcView).toList()));
    }

    @GetMapping("/crops/{id}")
    CropView getCrop(@PathVariable Long id) {
        var crop = crops.findById(id)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Crop not found"));
        return cropView(crop, kc.findAllByCropIdOrderByDaysFrom(id).stream()
            .map(CropController::kcView).toList());
    }

    @PostMapping("/crops")
    @ResponseStatus(HttpStatus.CREATED)
    CropView createCrop(@Valid @RequestBody CropInput in) {
        var c = crops.save(new CropProfile(in.name(), in.source(), in.description()));
        return cropView(c, List.of());
    }

    // ==================== KC STAGES ====================
    @PostMapping("/crops/{id}/kc-stages")
    @ResponseStatus(HttpStatus.CREATED)
    KcView addStage(@PathVariable Long id, @Valid @RequestBody KcInput in) {
        if (!crops.existsById(id)) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Crop not found");
        }
        var stage = kc.save(new KcStage(id, in.stage(), in.kc(), in.daysFrom(), in.daysTo()));
        return kcView(stage);
    }

    @GetMapping("/crops/{id}/kc-stages")
    List<KcView> getCropStages(@PathVariable Long id) {
        if (!crops.existsById(id)) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Crop not found");
        }
        return kc.findAllByCropIdOrderByDaysFrom(id).stream()
            .map(CropController::kcView).toList();
    }

    @GetMapping("/crops/{id}/kc-stages/{stage}")
    KcView getStage(@PathVariable Long id, @PathVariable String stage) {
        return kcView(kc.findByCropIdAndStageIgnoreCase(id, stage)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Kc stage not found")));
    }

    // ==================== CROP ASSESSMENTS ====================
    @PostMapping("/crop-assessments")
    @ResponseStatus(HttpStatus.CREATED)
    AssessmentView assess(@Valid @RequestBody AssessInput in, @AuthenticationPrincipal Jwt jwt) {
        farm.ownedPlot(in.plotId());

        if (!crops.existsById(in.cropId())) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Crop not found");
        }

        SuitabilityResult result = SuitabilityRules.assess(false, false);
        var a = assessments.save(new CropAssessment(in.cropId(), in.plotId(), jwt.getSubject(), result.status(), result.reason()));
        return new AssessmentView(a.id, a.cropId, a.plotId, a.status, a.reason, a.assessedOn);
    }

    @GetMapping("/crop-assessments/plots/{plotId}")
    List<AssessmentView> plotAssessments(@PathVariable UUID plotId, @AuthenticationPrincipal Jwt jwt) {
        return assessments.findAllByPlotIdAndOwnerSubOrderByIdDesc(plotId, jwt.getSubject()).stream()
            .map(a -> new AssessmentView(a.id, a.cropId, a.plotId, a.status, a.reason, a.assessedOn))
            .toList();
    }

    // ==================== PLANTINGS ====================
    @PostMapping("/plantings")
    @ResponseStatus(HttpStatus.CREATED)
    PlantingView createPlanting(@Valid @RequestBody PlantInput in, @AuthenticationPrincipal Jwt jwt) {
        farm.ownedPlot(in.plotId());

        if (!crops.existsById(in.cropId())) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "Crop not found");
        }

        var p = plantings.save(new Planting(in.plotId(), in.cropId(), jwt.getSubject(), in.plantedOn()));
        return new PlantingView(p.id, p.plotId, p.cropId, p.plantedOn, p.harvestedOn);
    }

    @GetMapping("/plantings/plots/{plotId}")
    List<PlantingView> plantingHistory(@PathVariable UUID plotId, @AuthenticationPrincipal Jwt jwt) {
        return plantings.findAllByPlotIdAndOwnerSubOrderByPlantedOnDesc(plotId, jwt.getSubject()).stream()
            .map(p -> new PlantingView(p.id, p.plotId, p.cropId, p.plantedOn, p.harvestedOn))
            .toList();
    }

    // ==================== ACTIVE CROP & DAILY KC ====================
    @GetMapping("/crops/plots/{plotId}/active")
    ActiveCropView getActiveCrop(@PathVariable UUID plotId, @RequestParam(defaultValue = "6") BigDecimal et0,
                                   @AuthenticationPrincipal Jwt jwt) {
        var p = plantings.findFirstByPlotIdAndOwnerSubAndHarvestedOnIsNullOrderByPlantedOnDesc(plotId, jwt.getSubject())
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "No active planting"));

        var c = crops.findById(p.cropId).orElseThrow();
        var stages = kc.findAllByCropIdOrderByDaysFrom(c.id);

        int daysSincePlanting = (int) ChronoUnit.DAYS.between(p.plantedOn, LocalDate.now());
        BigDecimal cropKc = KcCalculation.calculateDailyKc(stages, daysSincePlanting);
        BigDecimal et = KcCalculation.calculateEt(et0, cropKc);

        String currentStage = "Unknown";
        for (KcStage stage : stages) {
            if (daysSincePlanting >= stage.daysFrom && daysSincePlanting <= stage.daysTo) {
                currentStage = stage.stage;
                break;
            }
        }

        return new ActiveCropView(plotId, c.id, c.name, p.plantedOn, daysSincePlanting, currentStage, cropKc, et0, et, c.source);
    }

    @GetMapping("/crops/plots/{plotId}/daily-kc")
    DailyKcView getDailyKc(@PathVariable UUID plotId, @AuthenticationPrincipal Jwt jwt) {
        var p = plantings.findFirstByPlotIdAndOwnerSubAndHarvestedOnIsNullOrderByPlantedOnDesc(plotId, jwt.getSubject())
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "No active planting"));

        var c = crops.findById(p.cropId).orElseThrow();
        var stages = kc.findAllByCropIdOrderByDaysFrom(c.id);

        int daysSincePlanting = (int) ChronoUnit.DAYS.between(p.plantedOn, LocalDate.now());
        BigDecimal cropKc = KcCalculation.calculateDailyKc(stages, daysSincePlanting);

        String currentStage = "Unknown";
        for (KcStage stage : stages) {
            if (daysSincePlanting >= stage.daysFrom && daysSincePlanting <= stage.daysTo) {
                currentStage = stage.stage;
                break;
            }
        }

        return new DailyKcView(plotId, c.id, c.name, p.plantedOn, daysSincePlanting, currentStage, cropKc);
    }
}
