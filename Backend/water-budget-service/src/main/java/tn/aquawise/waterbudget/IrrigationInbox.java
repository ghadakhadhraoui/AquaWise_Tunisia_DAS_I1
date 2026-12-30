package tn.aquawise.waterbudget;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import jakarta.persistence.*;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import tn.aquawise.waterbudget.supply.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The copy of a journal record of MS6. It follows the record: created, changed, deleted. */
@Entity
@com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown=true)
class IrrigationReceipt {
    @Id public UUID recordId;
    public UUID plotId;
    public UUID farmId;
    public LocalDate date;
    public String ownerSub;
    @Column(precision=20,scale=8) public BigDecimal volumeM3;
    public String volumeKind;
    /** Time of the last event, so that an old event never replaces a newer one. */
    @com.fasterxml.jackson.annotation.JsonIgnore public Instant changedAt;
    public Instant recordedAt;
    @com.fasterxml.jackson.annotation.JsonIgnore public Boolean deleted;
}
interface ReceiptRepository extends JpaRepository<IrrigationReceipt, UUID> {
    Optional<IrrigationReceipt> findByRecordIdAndOwnerSub(UUID id, String owner);
    List<IrrigationReceipt> findByFarmIdAndOwnerSubAndDateGreaterThanEqual(UUID farmId, String owner, LocalDate from);
}

/** An event that is already in this table changes nothing. */
@Entity
@Table(name = "processed_event")
class ProcessedEvent {
    @Id UUID eventId;
    protected ProcessedEvent() {}
    ProcessedEvent(UUID eventId) { this.eventId = eventId; }
}
interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {}

@Service
class IrrigationInbox implements RecordedUse {
    private final ReceiptRepository receipts;
    private final PlanDayRepository plans;
    private final ProcessedEventRepository processed;
    private final JsonMapper json;
    IrrigationInbox(ReceiptRepository receipts, PlanDayRepository plans, ProcessedEventRepository processed, JsonMapper json) {
        this.receipts = receipts; this.plans = plans; this.processed = processed; this.json = json;
    }

    @Bean static Declarables bindings() {
        TopicExchange exchange = new TopicExchange("aquawise.events");
        var irrigation = new org.springframework.amqp.core.Queue("ms5.irrigation", true);
        var plan = new org.springframework.amqp.core.Queue("ms5.water-plan", true);
        return new Declarables(exchange, irrigation, plan,
            BindingBuilder.bind(irrigation).to(exchange).with("irrigation.recorded"),
            BindingBuilder.bind(irrigation).to(exchange).with("irrigation.deleted"),
            BindingBuilder.bind(plan).to(exchange).with("water.plan.created"),
            BindingBuilder.bind(plan).to(exchange).with("water.plan.revised"),
            BindingBuilder.bind(plan).to(exchange).with("water.plan.deleted"));
    }

    @RabbitListener(queues = "ms5.irrigation")
    @Transactional
    public void receive(Message message) {
        var event = read(message, "IrrigationRecorded", "IrrigationDeleted");
        UUID id = uuid(event, "recordId");
        if (seen(event)) return;
        Instant at = Instant.parse(event.path("occurredAt").asString());
        var old = receipts.findById(id).orElse(null);
        if (old != null && old.changedAt != null && old.changedAt.isAfter(at)) return;
        IrrigationReceipt receipt;
        if ("IrrigationDeleted".equals(event.path("eventType").asString())) {
            receipt = old == null ? new IrrigationReceipt() : old;
            receipt.recordId = id;
            receipt.deleted = true;
        } else {
            receipt = json.treeToValue(event, IrrigationReceipt.class);
            receipt.deleted = false;
            if (receipt.recordedAt == null) receipt.recordedAt = old != null && old.recordedAt != null ? old.recordedAt : at;
        }
        receipt.changedAt = at;
        receipts.save(receipt);
    }

    @RabbitListener(queues = "ms5.water-plan")
    @Transactional
    public void receivePlan(Message message) {
        var event = read(message, "WaterPlanCreated", "WaterPlanRevised", "WaterPlanDeleted");
        UUID planId = uuid(event, "planId"), plotId = uuid(event, "plotId");
        int revision = event.path("revision").asInt();
        if (revision < 1 || !event.path("days").isArray()) throw new AmqpRejectAndDontRequeueException("Invalid plan event");
        if ("WaterPlanDeleted".equals(event.path("eventType").asString())) {
            // A delete has the same revision as the last plan. A higher stored revision means this delete is old.
            if (!seen(event) && !plans.existsByPlanIdAndRevisionGreaterThan(planId, revision)) plans.deletePlan(planId);
            return;
        }
        if (seen(event) || plans.existsByPlanIdAndRevisionGreaterThanEqual(planId, revision)) return;
        plans.deletePlan(planId);
        for (JsonNode day : event.path("days")) {
            var copy = new PlanDayCopy();
            copy.planId = planId;
            copy.revision = revision;
            copy.plotId = plotId;
            copy.farmId = event.path("farmId").isNull() || event.path("farmId").isMissingNode() ? null : uuid(event, "farmId");
            copy.ownerSub = event.path("ownerSub").asString(null);
            copy.date = LocalDate.parse(day.path("date").asString());
            copy.cropUseM3 = number(day.path("cropUseM3"));
            copy.grossM3 = number(day.path("grossM3"));
            copy.plannedAt = Instant.parse(event.path("occurredAt").asString()).truncatedTo(java.time.temporal.ChronoUnit.MICROS);
            plans.save(copy);
        }
    }

    @Override
    public List<StorageProjection.Recorded> since(String ownerSub, UUID farmId, LocalDate from) {
        return receipts.findByFarmIdAndOwnerSubAndDateGreaterThanEqual(farmId, ownerSub, from).stream()
            .filter(receipt -> !Boolean.TRUE.equals(receipt.deleted))
            .map(receipt -> new StorageProjection.Recorded(receipt.plotId, receipt.date, receipt.volumeM3, receipt.recordedAt)).toList();
    }

    /** A message that can never be read is refused at once. A database error lets RabbitMQ send it again. */
    private JsonNode read(Message message, String... types) {
        JsonNode event;
        try { event = json.readTree(message.getBody()); }
        catch (RuntimeException error) { throw new AmqpRejectAndDontRequeueException("Invalid JSON", error); }
        if (!List.of(types).contains(event.path("eventType").asString("")) || event.path("schemaVersion").asInt(0) != 1)
            throw new AmqpRejectAndDontRequeueException("Unexpected event");
        try { Instant.parse(event.path("occurredAt").asString("")); }
        catch (java.time.DateTimeException error) { throw new AmqpRejectAndDontRequeueException("Event without a time", error); }
        return event;
    }

    private boolean seen(JsonNode event) {
        UUID id = uuid(event, "eventId");
        if (processed.existsById(id)) return true;
        processed.save(new ProcessedEvent(id));
        return false;
    }

    private static UUID uuid(JsonNode event, String field) {
        try { return UUID.fromString(event.path(field).asString("")); }
        catch (IllegalArgumentException error) { throw new AmqpRejectAndDontRequeueException("Event without " + field, error); }
    }
    private static BigDecimal number(JsonNode value) { return value.isNumber() ? value.decimalValue() : null; }
}

@RestController
class ReceiptController {
    private final ReceiptRepository receipts;
    ReceiptController(ReceiptRepository receipts) { this.receipts = receipts; }
    @GetMapping("/api/v1/irrigation-receipts/{id}")
    org.springframework.http.ResponseEntity<IrrigationReceipt> receipt(@PathVariable UUID id, java.security.Principal caller) {
        return org.springframework.http.ResponseEntity.of(receipts.findByRecordIdAndOwnerSub(id, caller.getName())
            .filter(receipt -> !Boolean.TRUE.equals(receipt.deleted)));
    }
}
