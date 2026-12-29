package tn.aquawise.waterdemand.messaging.publisher;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.mockito.ArgumentCaptor;
import tn.aquawise.waterdemand.entity.PlanEvent;
import tn.aquawise.waterdemand.messaging.event.WaterPlanEvent;
import tn.aquawise.waterdemand.repository.PlanEventRepository;
import tools.jackson.databind.json.JsonMapper;

import java.net.ConnectException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Unit test of the outbox: no database, no RabbitMQ (both are Mockito mocks). */
class PlanOutboxTest {
    private final PlanEventRepository events = mock(PlanEventRepository.class);
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final PlanOutbox outbox = new PlanOutbox(events, rabbit, JsonMapper.builder().build());

    @Test
    void eachEventTypeHasItsRoutingKey() {
        UUID plan = UUID.randomUUID(), plot = UUID.randomUUID();
        outbox.add(WaterPlanEvent.saved(plan, 1, plot, null, null, "farmer", List.of()));
        outbox.add(WaterPlanEvent.saved(plan, 2, plot, null, null, "farmer", List.of()));
        outbox.add(WaterPlanEvent.deleted(plan, 2, plot, null, null, "farmer"));

        var saved = ArgumentCaptor.forClass(PlanEvent.class);
        verify(events, times(3)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(PlanEvent::getRoutingKey)
                .containsExactly("water.plan.created", "water.plan.revised", "water.plan.deleted");
        assertThat(saved.getAllValues()).noneMatch(PlanEvent::isPublished);
        assertThat(saved.getAllValues().get(0).getBody()).contains("\"eventType\":\"WaterPlanCreated\"", "\"schemaVersion\":1");
        verifyNoInteractions(rabbit);
    }

    @Test
    void anAcceptedEventIsMarkedPublished() {
        var event = waiting();
        when(events.findById(event.getEventId())).thenReturn(java.util.Optional.of(event));

        outbox.send(event.getEventId());

        verify(rabbit).send(eq("aquawise.events"), eq("water.plan.created"), any(Message.class));
        assertThat(event.isPublished()).isTrue();
        verify(events).save(event);
    }

    @Test
    void whileRabbitMqIsDownTheEventsWaitInTheirOrder() {
        var first = waiting();
        var second = waiting();
        when(events.findTop50ByPublishedFalseAndCreatedAtBeforeOrderByCreatedAt(any())).thenReturn(List.of(first, second));
        doThrow(new AmqpConnectException(new ConnectException())).when(rabbit).send(anyString(), anyString(), any(Message.class));

        outbox.sendAgain();

        verify(rabbit, times(1)).send(anyString(), anyString(), any(Message.class)); // stops at the first failure
        assertThat(first.isPublished()).isFalse();
        assertThat(second.isPublished()).isFalse();
        verify(events, never()).save(any());
    }

    private static PlanEvent waiting() {
        return new PlanEvent(UUID.randomUUID(), "water.plan.created", "{}", Instant.now().minusSeconds(60));
    }
}
