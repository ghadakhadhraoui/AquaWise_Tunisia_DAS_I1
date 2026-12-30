package tn.aquawise.waterdemand.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.aquawise.waterdemand.entity.PlanEvent;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface PlanEventRepository extends JpaRepository<PlanEvent, UUID> {
    /** The oldest 50 events that RabbitMQ has not accepted yet. */
    List<PlanEvent> findTop50ByPublishedFalseAndCreatedAtBeforeOrderByCreatedAt(Instant limit);

    /** How many events wait for RabbitMQ. Monitoring shows it as aquawise_outbox_waiting. */
    long countByPublishedFalse();
}
