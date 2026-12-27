package tn.aquawise.journal;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
public class ProcessedPlanEvent {
    @Id private UUID eventId;
    private UUID planId;
    private int revision;
    protected ProcessedPlanEvent() {}
    public ProcessedPlanEvent(UUID eventId, UUID planId, int revision) {
        this.eventId = eventId; this.planId = planId; this.revision = revision;
    }
}