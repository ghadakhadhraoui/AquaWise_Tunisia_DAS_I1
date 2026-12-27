package tn.aquawise.journal;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.*;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.annotation.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableRabbit
@org.springframework.scheduling.annotation.EnableScheduling
@Profile("!test")
class JournalRabbitSetup {
    @Bean
    Declarables journalBindings() {
        TopicExchange exchange = new TopicExchange("aquawise.events");
        Queue queue = new Queue("ms6.water-plan", true);
        return new Declarables(exchange, queue,
            BindingBuilder.bind(queue).to(exchange).with("water.plan.created"),
            BindingBuilder.bind(queue).to(exchange).with("water.plan.revised"));
    }
}

@org.springframework.stereotype.Service
@Profile("!test")
public class JournalMessaging {
    private final RabbitTemplate rabbit;
    private final PlanDayCopyRepository plans;
    private final ProcessedPlanEventRepository processed;
    private final JsonMapper json = JsonMapper.builder().disable(tools.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
    private final JournalEventRepository outbox;
    private final org.springframework.transaction.support.TransactionTemplate newTransaction;
    JournalMessaging(RabbitTemplate rabbit, PlanDayCopyRepository plans, ProcessedPlanEventRepository processed,
                     JournalEventRepository outbox, org.springframework.transaction.PlatformTransactionManager transactions) {
        this.outbox = outbox;
        this.newTransaction = new org.springframework.transaction.support.TransactionTemplate(transactions);
        this.newTransaction.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.rabbit = rabbit; this.plans = plans; this.processed = processed;
    }
    public record Day(LocalDate date, BigDecimal cropUseM3, BigDecimal grossM3) {}
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    public record PlanEvent(UUID eventId, String eventType, int schemaVersion, UUID planId,
                            int revision, UUID plotId, List<Day> days) {}

    @RabbitListener(queues = "ms6.water-plan")
    @Transactional
    public void receive(Message message) {
        PlanEvent event;
        try {
            event = json.readValue(message.getBody(), PlanEvent.class);
        } catch (RuntimeException e) {
            throw new org.springframework.amqp.AmqpRejectAndDontRequeueException("Invalid plan JSON", e);
        }
        if (event.eventId() == null || event.planId() == null || event.plotId() == null || event.days() == null
                || event.schemaVersion() != 1 || event.revision() < 1
                || !("WaterPlanCreated".equals(event.eventType()) || "WaterPlanRevised".equals(event.eventType()))) {
            throw new org.springframework.amqp.AmqpRejectAndDontRequeueException("Invalid plan event");
        }
        if (processed.existsById(event.eventId())) return;
        if (!processed.existsByPlanIdAndRevisionGreaterThanEqual(event.planId(), event.revision())) {
            // A shorter revision removes the days that the plan no longer has.
            Set<LocalDate> dates = new HashSet<>();
            event.days().forEach(day -> dates.add(day.date()));
            plans.findByPlanId(event.planId()).stream().filter(old -> !dates.contains(old.getDate())).forEach(plans::delete);
            for (Day day : event.days()) {
                PlanDayCopy plan = plans.findByPlotIdAndDate(event.plotId(), day.date()).orElseGet(PlanDayCopy::new);
                plan.setPlanId(event.planId()); plan.setRevision(event.revision());
                plan.setPlotId(event.plotId()); plan.setDate(day.date());
                plan.setGrossM3(day.grossM3()); plan.setCropUseM3(day.cropUseM3());
                plans.save(plan);
            }
        }
        processed.save(new ProcessedPlanEvent(event.eventId(), event.planId(), event.revision()));
    }

    /** In the transaction of the record: both are saved, or none. */
    @org.springframework.context.event.EventListener
    public void save(IrrigationSaved saved) {
        Map<String, Object> body = new LinkedHashMap<>();
        var event = new JournalEvent();
        event.eventId = UUID.randomUUID();
        body.put("eventId", event.eventId);
        body.put("eventType", saved.deleted() ? "IrrigationDeleted" : "IrrigationRecorded"); body.put("schemaVersion", 1);
        body.put("occurredAt", Instant.now().toString()); body.put("producer", "ms6-irrigation-journal");
        body.put("recordId", saved.recordId()); body.put("ownerSub", saved.ownerSub());
        body.put("farmId", saved.farmId()); body.put("plotId", saved.plotId());
        body.put("date", saved.date()); body.put("volumeM3", saved.volumeM3());
        body.put("volumeKind", saved.volumeKind());
        event.routingKey = saved.deleted() ? "irrigation.deleted" : "irrigation.recorded";
        event.body = json.writeValueAsString(body);
        event.createdAt = Instant.now();
        outbox.save(event);
    }

    /** After the commit. A stopped RabbitMQ never blocks the farmer. */
    @TransactionalEventListener
    public void publish(IrrigationSaved saved) { sendWaiting(); }

    /** Sends the waiting events, oldest first. A crash can send one twice; consumers drop a known eventId. */
    @org.springframework.scheduling.annotation.Scheduled(initialDelay = 20_000, fixedDelay = 20_000)
    public synchronized void sendWaiting() {
        newTransaction.executeWithoutResult(status -> {
            for (JournalEvent event : outbox.findTop50ByPublishedFalseOrderByCreatedAt()) {
                try {
                    rabbit.send("aquawise.events", event.routingKey, MessageBuilder
                            .withBody(event.body.getBytes(java.nio.charset.StandardCharsets.UTF_8)).setContentType("application/json").build());
                } catch (org.springframework.amqp.AmqpException ex) {
                    LoggerFactory.getLogger(JournalMessaging.class).warn("Record saved, event {} waits for RabbitMQ: {}", event.eventId, ex.getMessage());
                    return;
                }
                event.published = true;
            }
        });
    }
}
