package tn.aquawise.environment.alerts;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "environment_notification")
public class Notification {
    @Id @GeneratedValue(strategy = GenerationType.UUID) public UUID id;
    /** User ID from the Keycloak token. Other farmers never see this row. */
    @com.fasterxml.jackson.annotation.JsonIgnore public String ownerSub;
    @Column(name = "alert_id", nullable = false, unique = true) public UUID alertId;
    /** The forecast alert that made it. Null for a weather condition, and in rows saved before this column. */
    @com.fasterxml.jackson.annotation.JsonIgnore public UUID forecastAlertId;
    @Column(nullable = false) public UUID plotId;
    public UUID farmId;
    public String title;
    @Column(length = 500) public String message;
    public Instant createdAt;
    @Column(name = "is_read") public boolean read;
    public Instant readAt;
    public boolean demoData;
}
