package tn.aquawise.events;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Versioned integration event published after MS4 persists a weekly estimate. */
public record WaterPlanCreated(int schemaVersion, UUID eventId, UUID estimateId, Long plotId,
                               String ownerSub, LocalDate from, LocalDate to, BigDecimal totalM3,
                               List<DailyPlanItem> dailyPlan) {
    public record DailyPlanItem(LocalDate date, BigDecimal plannedM3, BigDecimal etcMm) { }
}
