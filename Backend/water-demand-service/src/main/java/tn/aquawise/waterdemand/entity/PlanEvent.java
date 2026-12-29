package tn.aquawise.waterdemand.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** An event for MS5 and MS6, saved in the same transaction as its plan (the outbox). */
@Entity
@Table(name = "plan_event")
public class PlanEvent {
    @Id
    private UUID eventId;

    @Column(nullable = false)
    private String routingKey;

    @Column(nullable = false, length = 8000)
    private String body;

    /** False until RabbitMQ accepted the message. */
    private boolean published;

    @Column(nullable = false)
    private Instant createdAt;

    protected PlanEvent() {}

    public PlanEvent(UUID eventId, String routingKey, String body, Instant createdAt) {
        this.eventId = eventId;
        this.routingKey = routingKey;
        this.body = body;
        this.createdAt = createdAt;
    }

    public UUID getEventId() { return eventId; }
    public String getRoutingKey() { return routingKey; }
    public String getBody() { return body; }
    public boolean isPublished() { return published; }
    public Instant getCreatedAt() { return createdAt; }

    public void markPublished() { published = true; }
}
