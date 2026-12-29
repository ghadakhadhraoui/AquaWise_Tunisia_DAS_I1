package tn.aquawise.waterdemand.messaging.publisher;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.aquawise.waterdemand.config.RabbitConfig;
import tn.aquawise.waterdemand.entity.PlanEvent;
import tn.aquawise.waterdemand.messaging.event.WaterPlanEvent;
import tn.aquawise.waterdemand.repository.PlanEventRepository;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

/**
 * Transactional outbox. Step 1, add(): the event is saved in the same transaction as the plan.
 * Step 2, send(): after the commit, it goes to RabbitMQ. A stopped RabbitMQ never blocks a farmer:
 * sendAgain() retries the waiting events every 20 seconds.
 */
@Component
public class PlanOutbox {
    public static final String PLAN_CREATED_KEY = "water.plan.created";
    public static final String PLAN_REVISED_KEY = "water.plan.revised";
    public static final String PLAN_DELETED_KEY = "water.plan.deleted";

    private static final Logger LOG = LoggerFactory.getLogger(PlanOutbox.class);

    private final PlanEventRepository events;
    private final RabbitTemplate rabbit;
    private final JsonMapper json;

    public PlanOutbox(PlanEventRepository events, RabbitTemplate rabbit, JsonMapper json) {
        this.events = events;
        this.rabbit = rabbit;
        this.json = json;
    }

    /** Call inside the transaction that saves the plan, then send() after the commit. */
    public UUID add(WaterPlanEvent event) {
        events.save(new PlanEvent(event.eventId(), routingKey(event.eventType()), json.writeValueAsString(event),
                Instant.now()));
        return event.eventId();
    }

    public void send(UUID eventId) {
        events.findById(eventId).ifPresent(this::publish);
    }

    /** A crash between the two steps can send an event twice; consumers drop a known eventId. */
    @Scheduled(initialDelayString = "${ms4.outbox.every:PT20S}", fixedDelayString = "${ms4.outbox.every:PT20S}")
    void sendAgain() {
        for (var event : events.findTop50ByPublishedFalseAndCreatedAtBeforeOrderByCreatedAt(Instant.now().minusSeconds(10))) {
            if (!publish(event)) {
                return; // Still down: keep the order and try at the next turn.
            }
        }
    }

    private boolean publish(PlanEvent event) {
        try {
            rabbit.send(RabbitConfig.EXCHANGE, event.getRoutingKey(), MessageBuilder
                    .withBody(event.getBody().getBytes(StandardCharsets.UTF_8))
                    .setContentType("application/json").build());
        } catch (AmqpException error) {
            LOG.warn("Plan saved, event {} waits for RabbitMQ: {}", event.getEventId(), error.getMessage());
            return false;
        }
        event.markPublished();
        events.save(event);
        return true;
    }

    static String routingKey(String eventType) {
        return switch (eventType) {
            case WaterPlanEvent.PLAN_CREATED -> PLAN_CREATED_KEY;
            case WaterPlanEvent.PLAN_REVISED -> PLAN_REVISED_KEY;
            case WaterPlanEvent.PLAN_DELETED -> PLAN_DELETED_KEY;
            default -> throw new IllegalArgumentException("Unknown event type " + eventType);
        };
    }
}
