package tn.aquawise.journal;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** A message for MS5, saved in the same transaction as the record. published is false until RabbitMQ accepted it. */
@Entity
@Table(name = "journal_event")
class JournalEvent {
    @Id UUID eventId;
    @Column(nullable = false) String routingKey;
    @Column(nullable = false, length = 4000) String body;
    @Column(nullable = false) Instant createdAt;
    boolean published;
}

interface JournalEventRepository extends JpaRepository<JournalEvent, UUID> {
    List<JournalEvent> findTop50ByPublishedFalseOrderByCreatedAt();
}
