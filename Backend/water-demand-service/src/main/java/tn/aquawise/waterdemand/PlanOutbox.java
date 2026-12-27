package tn.aquawise.waterdemand;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.slf4j.*;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/** An event for MS5 and MS6, saved in the same transaction as its plan. */
@Entity
@Table(name = "plan_event")
class PlanEvent {
    @Id UUID eventId;
    @Column(nullable = false) String routingKey;
    @Column(nullable = false, length = 8000) String body;
    /** False until RabbitMQ accepted the message. */
    boolean published;
    @Column(nullable = false) Instant createdAt;
}

interface PlanEventRepository extends JpaRepository<PlanEvent, UUID> {
    List<PlanEvent> findTop50ByPublishedFalseAndCreatedAtBeforeOrderByCreatedAt(Instant limit);
}

/** A stopped RabbitMQ never blocks a farmer: the plan is saved, and its event is sent again later. */
@Component
@EnableScheduling
public class PlanOutbox {
    /** One day of a plan. A null gross volume means that the efficiency is unknown. */
    public record Day(LocalDate date, BigDecimal cropUseM3, BigDecimal grossM3) {}
    public record Plan(UUID planId, int revision, UUID plotId, UUID farmId, UUID plantingId, String ownerSub, List<Day> days) {}

    private static final Logger LOG = LoggerFactory.getLogger(PlanOutbox.class);
    private final PlanEventRepository events;
    private final RabbitTemplate rabbit;
    private final JsonMapper json;
    private final TransactionTemplate transaction;

    PlanOutbox(PlanEventRepository events, RabbitTemplate rabbit, JsonMapper json, TransactionTemplate transaction) {
        this.events = events; this.rabbit = rabbit; this.json = json; this.transaction = transaction;
    }

    /** Call inside the transaction that saves the plan, then send() after the commit. */
    public UUID add(Plan plan) {
        boolean first = plan.revision() == 1;
        Map<String, Object> body = new LinkedHashMap<>();
        var event = new PlanEvent();
        event.eventId = UUID.randomUUID();
        body.put("eventId", event.eventId);
        body.put("eventType", first ? "WaterPlanCreated" : "WaterPlanRevised");
        body.put("schemaVersion", 1);
        body.put("occurredAt", Instant.now().toString());
        body.put("producer", "ms4-water-demand");
        body.put("planId", plan.planId());
        body.put("revision", plan.revision());
        body.put("ownerSub", plan.ownerSub());
        body.put("farmId", plan.farmId());
        body.put("plotId", plan.plotId());
        body.put("plantingId", plan.plantingId());
        body.put("days", plan.days());
        event.routingKey = first ? "water.plan.created" : "water.plan.revised";
        event.body = json.writeValueAsString(body);
        event.createdAt = Instant.now();
        events.save(event);
        return event.eventId;
    }

    <T> T inTransaction(java.util.function.Supplier<T> work) { return transaction.execute(status -> work.get()); }

    public void send(UUID eventId) { events.findById(eventId).ifPresent(this::send); }

    private boolean send(PlanEvent event) {
        try {
            rabbit.send("aquawise.events", event.routingKey, MessageBuilder
                .withBody(event.body.getBytes(java.nio.charset.StandardCharsets.UTF_8)).setContentType("application/json").build());
        } catch (AmqpException error) {
            LOG.warn("Plan saved, event {} waits for RabbitMQ: {}", event.eventId, error.getMessage());
            return false;
        }
        event.published = true;
        events.save(event);
        return true;
    }

    /** A crash between the two steps can send an event twice; consumers drop a known eventId. */
    @Scheduled(initialDelayString = "${ms4.outbox.every:PT20S}", fixedDelayString = "${ms4.outbox.every:PT20S}")
    void sendAgain() {
        for (var event : events.findTop50ByPublishedFalseAndCreatedAtBeforeOrderByCreatedAt(Instant.now().minusSeconds(10)))
            if (!send(event)) return; // Still down: keep the order and try at the next turn.
    }
}
