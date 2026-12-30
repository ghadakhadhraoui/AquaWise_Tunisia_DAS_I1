package tn.aquawise.waterbudget.supply;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

/** The endpoint written by Emna Dridi, for the plans of the signed-in farmer only. */
@RestController
@RequestMapping("/api/water-plans")
@io.swagger.v3.oas.annotations.responses.ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Missing or invalid token", content = @io.swagger.v3.oas.annotations.media.Content),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Access denied", content = @io.swagger.v3.oas.annotations.media.Content)
})
@Tag(name = "Water Plans", description = "Plans recus de MS4 par RabbitMQ")
class WaterPlanController {
    private final PlanDayRepository days;

    WaterPlanController(PlanDayRepository days) { this.days = days; }

    record PlanDay(UUID id, UUID planId, int revision, LocalDate planDate, BigDecimal cropUseM3, BigDecimal grossM3) {}

    @Operation(summary = "Voir les jours de plan recus")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    List<PlanDay> all(Principal caller) {
        return days.findByOwnerSubOrderByDateDesc(caller.getName()).stream()
            .map(day -> new PlanDay(day.id, day.planId, day.revision, day.date, day.cropUseM3, day.grossM3)).toList();
    }
}
