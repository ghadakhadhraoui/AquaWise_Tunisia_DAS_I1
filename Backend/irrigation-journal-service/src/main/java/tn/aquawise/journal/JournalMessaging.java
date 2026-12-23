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
    public JournalMessaging(RabbitTemplate rabbit, PlanDayCopyRepository plans, ProcessedPlanEventRepository processed) {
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

    @TransactionalEventListener
    public void publish(IrrigationSaved saved) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("eventId", saved.recordId().toString());
        event.put("eventType", "IrrigationRecorded"); event.put("schemaVersion", 1);
        event.put("occurredAt", Instant.now().toString()); event.put("producer", "ms6-irrigation-journal");
        event.put("recordId", saved.recordId().toString()); event.put("ownerSub", saved.ownerSub());
        event.put("farmId", saved.farmId().toString()); event.put("plotId", saved.plotId().toString());
        event.put("date", saved.date().toString()); event.put("volumeM3", saved.volumeM3());
        event.put("volumeKind", saved.volumeKind());
        try {
            rabbit.send("aquawise.events", "irrigation.recorded", MessageBuilder
                    .withBody(json.writeValueAsBytes(event)).setContentType("application/json").build());
        } catch (RuntimeException ex) {
            LoggerFactory.getLogger(JournalMessaging.class).error("Record saved but RabbitMQ publish failed: {}", saved.recordId(), ex);
        }
    }
}