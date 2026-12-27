package tn.aquawise.waterdemand;

import feign.FeignException;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.waterdemand.calculator.WaterDemandCalculator;
import tools.jackson.databind.json.JsonMapper;

@FeignClient(name="ms1-farm-plot")
interface PlanFarmClient {
    record Access(UUID plotId, UUID farmId, String ownerSub, boolean allowed, double areaM2,
                  java.math.BigDecimal latitude, java.math.BigDecimal longitude) {}
    @GetMapping("/internal/plots/{id}/access")
    Access check(@PathVariable("id") UUID id, @RequestHeader("Authorization") String token);
}

@Entity
class WaterPlan {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    public UUID plotId;
    public LocalDate date;
    public double cropUseM3;
    public double grossM3;
    public Double et0Mm;
    /** MANUAL, or the weather provider used by MS2. */
    public String et0Source;
    public Boolean staleWeather;
    public Boolean demoWeather;
}
interface WaterPlanRepository extends JpaRepository<WaterPlan, UUID> {}

@Service
class WaterPlanService {
    private final PlanFarmClient farm;
    private final ForecastEt0 forecast;
    private final WaterPlanRepository plans;
    private final RabbitTemplate rabbit;
    private final JsonMapper json;
    private final WaterDemandCalculator calculator = new WaterDemandCalculator();

    WaterPlanService(PlanFarmClient farm, ForecastEt0 forecast, WaterPlanRepository plans, RabbitTemplate rabbit, JsonMapper json) {
        this.farm = farm; this.forecast = forecast; this.plans = plans; this.rabbit = rabbit; this.json = json;
    }
    @Bean static TopicExchange events() { return new TopicExchange("aquawise.events"); }
    /** Without et0, MS4 asks MS2 for the forecast at the plot's coordinates. */
    record Input(@NotNull UUID plotId, @NotNull LocalDate date, @PositiveOrZero @Max(100) Double et0,
                 @Positive @Max(10) double kc, @DecimalMin("0.01") @Max(1) double efficiency) {}

    WaterPlan create(Input input, String token) {
        PlanFarmClient.Access access;
        try { access = farm.check(input.plotId(), token); }
        catch (FeignException e) {
            throw new ResponseStatusException(switch(e.status()) {
                case 401 -> HttpStatus.UNAUTHORIZED;
                case 403 -> HttpStatus.FORBIDDEN;
                case 404 -> HttpStatus.NOT_FOUND;
                default -> HttpStatus.SERVICE_UNAVAILABLE;
            }, "MS1 plot access check failed");
        }
        if (access == null || !access.allowed() || !input.plotId().equals(access.plotId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        WaterPlan plan = new WaterPlan();
        plan.plotId = input.plotId();
        plan.date = input.date();
        if (input.et0() != null) {
            plan.et0Mm = input.et0();
            plan.et0Source = "MANUAL";
        } else {
            var weather = forecast.find(access.latitude(), access.longitude(), input.date());
            plan.et0Mm = weather.et0Mm();
            plan.et0Source = weather.provider();
            plan.staleWeather = weather.stale();
            plan.demoWeather = weather.demoData();
        }
        double etc = calculator.calculateETc(plan.et0Mm, input.kc());
        plan.cropUseM3 = calculator.calculateCropUse(etc, access.areaM2());
        plan.grossM3 = calculator.calculateGrossVolume(plan.cropUseM3, input.efficiency());
        plans.save(plan);
        Map<String,Object> event = Map.of("eventId", UUID.randomUUID(), "eventType", "WaterPlanCreated",
            "schemaVersion", 1, "planId", plan.id, "revision", 1, "plotId", plan.plotId,
            "occurredAt", Instant.now().toString(), "ownerSub", access.ownerSub(), "farmId", access.farmId(),
            "days", List.of(Map.of("date", plan.date, "grossM3", plan.grossM3, "cropUseM3", plan.cropUseM3)));
        rabbit.send("aquawise.events", "water.plan.created", MessageBuilder
            .withBody(json.writeValueAsBytes(event)).setContentType("application/json").build());
        return plan;
    }
}

@RestController
class WaterPlanController {
    private final WaterPlanService service;
    WaterPlanController(WaterPlanService service) { this.service = service; }
    @PostMapping("/api/v1/water-plans")
    @ResponseStatus(HttpStatus.CREATED)
    WaterPlan create(@jakarta.validation.Valid @RequestBody WaterPlanService.Input input,
                     @RequestHeader("Authorization") String token) {
        return service.create(input, token);
    }
}
