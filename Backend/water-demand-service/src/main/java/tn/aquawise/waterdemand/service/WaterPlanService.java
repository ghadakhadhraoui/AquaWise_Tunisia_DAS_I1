package tn.aquawise.waterdemand.service;

import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.waterdemand.calculator.WaterDemandCalculator;
import tn.aquawise.waterdemand.client.ms1.FarmPlotClient;
import tn.aquawise.waterdemand.dto.request.WaterPlanRequest;
import tn.aquawise.waterdemand.dto.response.WaterPlanResponse;
import tn.aquawise.waterdemand.entity.WaterPlan;
import tn.aquawise.waterdemand.messaging.event.WaterPlanEvent;
import tn.aquawise.waterdemand.messaging.publisher.PlanOutbox;
import tn.aquawise.waterdemand.repository.WaterPlanRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** One day of water for one plot: MS1 checks the owner, MS2 gives ET0 when the farmer does not. */
@Service
public class WaterPlanService {
    private final FarmPlotClient farms;
    private final ForecastEt0Service forecast;
    private final WaterPlanRepository plans;
    private final PlanOutbox outbox;
    private final TransactionTemplate transaction;
    private final WaterDemandCalculator calculator;

    public WaterPlanService(FarmPlotClient farms, ForecastEt0Service forecast, WaterPlanRepository plans,
                            PlanOutbox outbox, TransactionTemplate transaction, WaterDemandCalculator calculator) {
        this.farms = farms;
        this.forecast = forecast;
        this.plans = plans;
        this.outbox = outbox;
        this.transaction = transaction;
        this.calculator = calculator;
    }

    public WaterPlanResponse create(WaterPlanRequest request, String token) {
        FarmPlotClient.PlotAccess access = checkAccess(request.plotId(), token);

        WaterPlan plan = new WaterPlan();
        plan.setPlotId(request.plotId());
        plan.setDate(request.date());
        if (request.et0() != null) {
            plan.setEt0Mm(request.et0());
            plan.setEt0Source("MANUAL");
        } else {
            var et0 = forecast.find(access.latitude(), access.longitude(), request.date(), token);
            plan.setEt0Mm(et0.et0Mm());
            plan.setEt0Source(et0.provider());
            plan.setStaleWeather(et0.stale());
            plan.setDemoWeather(et0.demoData());
        }
        double etc = calculator.calculateETc(plan.getEt0Mm(), request.kc());
        plan.setCropUseM3(calculator.calculateCropUse(etc, access.areaM2()));
        plan.setGrossM3(calculator.calculateGrossVolume(plan.getCropUseM3(), request.efficiency()));

        // The plan and its event are saved together; RabbitMQ is called only after the commit.
        UUID eventId = transaction.execute(status -> {
            plans.save(plan);
            var day = new WaterPlanEvent.Day(plan.getDate(), BigDecimal.valueOf(plan.getCropUseM3()),
                    BigDecimal.valueOf(plan.getGrossM3()));
            return outbox.add(WaterPlanEvent.saved(plan.getId(), 1, plan.getPlotId(), access.farmId(), null,
                    access.ownerSub(), List.of(day)));
        });
        outbox.send(eventId);
        return toResponse(plan);
    }

    private FarmPlotClient.PlotAccess checkAccess(UUID plotId, String token) {
        FarmPlotClient.PlotAccess access;
        try {
            access = farms.checkPlotAccess(plotId, token);
        } catch (FeignException e) {
            throw new ResponseStatusException(switch (e.status()) {
                case 401 -> HttpStatus.UNAUTHORIZED;
                case 403 -> HttpStatus.FORBIDDEN;
                case 404 -> HttpStatus.NOT_FOUND;
                default -> HttpStatus.SERVICE_UNAVAILABLE;
            }, "MS1 plot access check failed");
        }
        if (access == null || !access.allowed() || !plotId.equals(access.plotId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return access;
    }

    private static WaterPlanResponse toResponse(WaterPlan plan) {
        return new WaterPlanResponse(plan.getId(), plan.getPlotId(), plan.getDate(), plan.getCropUseM3(),
                plan.getGrossM3(), plan.getEt0Mm(), plan.getEt0Source(), plan.getStaleWeather(), plan.getDemoWeather());
    }
}
