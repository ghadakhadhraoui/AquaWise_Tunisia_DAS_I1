package tn.aquawise.waterdemand.messaging.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * The JSON message sent to RabbitMQ (exchange aquawise.events) for MS5 and MS6.
 * Volumes are in m³. A null grossM3 means that the irrigation efficiency is unknown.
 */
public record WaterPlanEvent(UUID eventId, String eventType, int schemaVersion, String occurredAt, String producer,
                             UUID planId, int revision, String ownerSub, UUID farmId, UUID plotId, UUID plantingId,
                             List<Day> days) {

    public static final String PLAN_CREATED = "WaterPlanCreated";
    public static final String PLAN_REVISED = "WaterPlanRevised";
    public static final String PLAN_DELETED = "WaterPlanDeleted";

    public record Day(LocalDate date, BigDecimal cropUseM3, BigDecimal grossM3) {}

    /** Revision 1 is a new plan; a higher revision replaces the previous one. */
    public static WaterPlanEvent saved(UUID planId, int revision, UUID plotId, UUID farmId, UUID plantingId,
                                       String ownerSub, List<Day> days) {
        return create(revision == 1 ? PLAN_CREATED : PLAN_REVISED, planId, revision, plotId, farmId, plantingId,
                ownerSub, days);
    }

    /** The owner deleted the plan. No days: consumers should forget the plan. */
    public static WaterPlanEvent deleted(UUID planId, int revision, UUID plotId, UUID farmId, UUID plantingId,
                                         String ownerSub) {
        return create(PLAN_DELETED, planId, revision, plotId, farmId, plantingId, ownerSub, List.of());
    }

    private static WaterPlanEvent create(String type, UUID planId, int revision, UUID plotId, UUID farmId,
                                         UUID plantingId, String ownerSub, List<Day> days) {
        return new WaterPlanEvent(UUID.randomUUID(), type, 1, Instant.now().toString(), "ms4-water-demand",
                planId, revision, ownerSub, farmId, plotId, plantingId, List.copyOf(days));
    }
}
