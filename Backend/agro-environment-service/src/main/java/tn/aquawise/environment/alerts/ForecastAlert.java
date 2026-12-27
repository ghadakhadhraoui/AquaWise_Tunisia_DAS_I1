package tn.aquawise.environment.alerts;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** What the farmer wants to be warned about in the coming seven days. */
@Entity
@Table(name = "forecast_alert")
public class ForecastAlert {
    @Id @GeneratedValue(strategy = GenerationType.UUID) public UUID id;
    /** User ID from the Keycloak token. Other farmers never see this row. */
    @com.fasterxml.jackson.annotation.JsonIgnore public String ownerSub;
    @Column(nullable = false) public UUID farmId;
    @Column(nullable = false, length = 80) public String name;
    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(nullable = false, length = 64) public AlertType type;
    /** °C for heat, mm for rain, number of days for dry weather. */
    @Column(nullable = false, precision = 19, scale = 6) public BigDecimal threshold;
    public boolean enabled;
    /** True after the farmer was notified, until the risk leaves the forecast. Prevents duplicates. */
    public boolean notified;
    public Instant createdAt;
    public Instant updatedAt;
    @Version public Long version;

    @PrePersist void created() { createdAt = Instant.now(); updatedAt = createdAt; }
    @PreUpdate void modified() { updatedAt = Instant.now(); }
}
