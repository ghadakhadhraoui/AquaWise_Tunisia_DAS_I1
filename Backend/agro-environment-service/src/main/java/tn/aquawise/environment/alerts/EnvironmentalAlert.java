package tn.aquawise.environment.alerts;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "environmental_alert")
public class EnvironmentalAlert {
    public enum Status { ACTIVE, ACKNOWLEDGED, RESOLVED }

    @Id @GeneratedValue(strategy = GenerationType.UUID) public UUID id;
    /** User ID from the Keycloak token. Other farmers never see this row. */
    @com.fasterxml.jackson.annotation.JsonIgnore public String ownerSub;
    @Column(nullable = false) public UUID plotId;
    public UUID farmId;
    // Snapshot identifiers, not a cascading relationship: deleting a rule preserves history.
    @Column(nullable = false) public UUID ruleId;
    @Column(name = "active_rule_id", unique = true) public UUID activeRuleId;
    public String ruleName;
    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(length = 64) public AlertRule.Metric metric;
    @Enumerated(EnumType.STRING) public AlertEngine.Operator operator;
    @Column(precision = 19, scale = 6) public BigDecimal observedValue;
    @Column(precision = 19, scale = 6) public BigDecimal threshold;
    public String unit;
    @Column(length = 500) public String message;
    @Enumerated(EnumType.STRING) public Status status;
    public Instant triggeredAt;
    public Instant acknowledgedAt;
    public Instant resolvedAt;
    public String resolutionReason;
    public String source;
    public Instant sourceTimestamp;
    public boolean demoData;
}
