package tn.aquawise.waterbudget.supply;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One day of a plan of MS4, copied from its event. MS5 never reads the database of MS4. */
@Entity
@Table(name = "plan_day_copy", uniqueConstraints = @UniqueConstraint(columnNames = {"plan_id", "plan_date"}))
public class PlanDayCopy {
    @Id public UUID id = UUID.randomUUID();
    @Column(name = "plan_id", nullable = false) public UUID planId;
    public int revision;
    public UUID farmId;
    @Column(nullable = false) public UUID plotId;
    public String ownerSub;
    @Column(name = "plan_date", nullable = false) public LocalDate date;
    @Column(precision = 20, scale = 8) public BigDecimal cropUseM3;
    /** Null when the irrigation efficiency is unknown. */
    @Column(precision = 20, scale = 8) public BigDecimal grossM3;
    /** When two plans cover the same plot and day, the newer one counts. */
    @Column(nullable = false) public Instant plannedAt;
}
