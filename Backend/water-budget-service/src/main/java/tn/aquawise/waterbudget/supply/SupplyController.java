package tn.aquawise.waterbudget.supply;

import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Water Supply", description = "Deliveries, basin readings, projection and season scenarios")
class SupplyController {
    private final SupplyService supply;
    SupplyController(SupplyService supply) { this.supply = supply; }

    /** The source can be named by its farm or by its id. */
    record NewDelivery(UUID farmId, Long sourceId, @NotNull LocalDate expectedDate, @Positive BigDecimal expectedVolumeM3) {}
    record Received(@NotNull LocalDate receivedDate, @Positive BigDecimal volumeM3, @Positive BigDecimal durationMin, @Positive BigDecimal flowLps) {}
    record NewReading(UUID farmId, Long sourceId, Instant readAt, @NotNull @PositiveOrZero BigDecimal volumeM3) {}

    @Operation(summary = "Enter an expected delivery")
    @PostMapping("/water-deliveries")
    @ResponseStatus(HttpStatus.CREATED)
    Delivery expect(@Valid @RequestBody NewDelivery input, Principal caller) { return supply.expect(caller.getName(), input); }

    @Operation(summary = "List the deliveries of one farm")
    @GetMapping("/water-deliveries")
    List<Delivery> deliveries(@RequestParam UUID farmId, Principal caller) { return supply.deliveries(caller.getName(), farmId); }

    @Operation(summary = "Confirm a delivery: its date, and its volume or its duration and flow")
    @PatchMapping("/water-deliveries/{id}/received")
    Delivery received(@PathVariable UUID id, @Valid @RequestBody Received input, Principal caller) { return supply.receive(caller.getName(), id, input); }

    @Operation(summary = "Delete a delivery entered by mistake")
    @DeleteMapping("/water-deliveries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id, Principal caller) { supply.delete(caller.getName(), id); }

    @Operation(summary = "Enter the level of a basin")
    @PostMapping("/storage-readings")
    @ResponseStatus(HttpStatus.CREATED)
    StorageReading read(@Valid @RequestBody NewReading input, Principal caller) { return supply.read(caller.getName(), input); }

    @Operation(summary = "Deliveries with their lateness, and how long the basin lasts")
    @GetMapping("/water-supply-status")
    SupplyService.Status status(@RequestParam UUID farmId, Principal caller) { return supply.status(caller.getName(), farmId); }

    @Operation(summary = "Low, typical and high water demand by month, next to what you declared")
    @GetMapping("/seasonal-water-budget")
    SupplyService.Season season(@RequestParam UUID plantingId, @RequestParam(defaultValue = "3") @Min(1) @Max(12) int months,
                                @Parameter(description = "First month, for example 2027-07. The current month when absent.")
                                @RequestParam(required = false) YearMonth from, Principal caller,
                                @Parameter(hidden = true) @RequestHeader("Authorization") String token) {
        return supply.season(caller.getName(), plantingId, from, months, token);
    }
}
