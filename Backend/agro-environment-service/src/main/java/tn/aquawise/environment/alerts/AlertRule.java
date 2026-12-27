package tn.aquawise.environment.alerts;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "alert_rule")
public class AlertRule {
    public enum Metric {
        ET0_MM("ET0", "mm"), SOIL_PH("Soil pH", "pH"),
        TEMPERATURE_C("Snapshot temperature", "°C"), DAILY_MAX_TEMPERATURE_C("Daily maximum temperature", "°C"),
        DAILY_RAIN_MM("Daily rainfall", "mm/day"), WIND_SPEED_KMH("Wind speed", "km/h"), HUMIDITY_PERCENT("Humidity", "%");
        public final String label;
        public final String unit;
        Metric(String label, String unit) { this.label = label; this.unit = unit; }
    }

    @Id @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;
    /** User ID from the Keycloak token. Other farmers never see this row. */
    @com.fasterxml.jackson.annotation.JsonIgnore public String ownerSub;
    public UUID farmId;
    @Column(nullable = false) public UUID plotId;
    @Column(nullable = false, length = 80) public String name;
    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(nullable = false, length = 64) public Metric metric;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public AlertEngine.Operator operator;
    @Column(nullable = false, precision = 19, scale = 6) public BigDecimal threshold;
    public boolean enabled;
    public Instant createdAt;
    public Instant updatedAt;
    @Version public Long version;

    @PrePersist void created() { createdAt = Instant.now(); updatedAt = createdAt; }
    @PreUpdate void modified() { updatedAt = Instant.now(); }
}
