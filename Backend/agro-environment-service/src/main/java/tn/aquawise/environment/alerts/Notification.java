package tn.aquawise.environment.alerts;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "environment_notification")
public class Notification {
    @Id @GeneratedValue(strategy = GenerationType.UUID) public UUID id;
    @Column(name = "alert_id", nullable = false, unique = true) public UUID alertId;
    @Column(nullable = false) public UUID plotId;
    public UUID farmId;
    public String title;
    @Column(length = 500) public String message;
    public Instant createdAt;
    @Column(name = "is_read") public boolean read;
    public Instant readAt;
    public boolean demoData;
}
