package tn.aquawise.waterbudget;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import jakarta.persistence.*;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.json.JsonMapper;

// A receipt is historical evidence of a creation, not the editable journal balance.
@Entity
@com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown=true)
class IrrigationReceipt {
    @Id public UUID recordId;
    public UUID plotId;
    public LocalDate date;
    public String ownerSub;
    @Column(precision=20,scale=8) public BigDecimal volumeM3;
    public String volumeKind;
}
interface ReceiptRepository extends JpaRepository<IrrigationReceipt, UUID> {
    Optional<IrrigationReceipt> findByRecordIdAndOwnerSub(UUID id, String owner);
}

@Service
class IrrigationInbox {
    private final ReceiptRepository receipts;
    private final JsonMapper json;
    IrrigationInbox(ReceiptRepository receipts, JsonMapper json) { this.receipts = receipts; this.json = json; }

    @Bean static Declarables bindings() {
        TopicExchange exchange = new TopicExchange("aquawise.events");
        var queue = new org.springframework.amqp.core.Queue("ms5.irrigation", true);
        return new Declarables(exchange, queue, BindingBuilder.bind(queue).to(exchange).with("irrigation.recorded"));
    }

    @RabbitListener(queues = "ms5.irrigation")
    void receive(Message message) {
        var event = json.readTree(message.getBody());
        if (!"IrrigationRecorded".equals(event.path("eventType").asString()) || event.path("schemaVersion").asInt()!=1)
            throw new org.springframework.amqp.AmqpRejectAndDontRequeueException("Unexpected irrigation event");
        var receipt = json.treeToValue(event, IrrigationReceipt.class);
        receipts.save(receipt);
    }
}

@RestController
class ReceiptController {
    private final ReceiptRepository receipts;
    ReceiptController(ReceiptRepository receipts) { this.receipts = receipts; }
    @GetMapping("/api/v1/irrigation-receipts/{id}")
    org.springframework.http.ResponseEntity<IrrigationReceipt> receipt(@PathVariable UUID id, java.security.Principal caller) {
        return org.springframework.http.ResponseEntity.of(receipts.findByRecordIdAndOwnerSub(id, caller.getName()));
    }
}
