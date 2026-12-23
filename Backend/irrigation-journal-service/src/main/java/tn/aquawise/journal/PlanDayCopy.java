package tn.aquawise.journal;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

// One current copy per plot/day. MS4 event ingestion is a later integration.
@Entity
// The database allows only one current copy for a given plot and calendar day.
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"plot_id", "date"}))
public class PlanDayCopy {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false)
    // ID of the original MS4 plan; this entity has its own separate row ID.
    private UUID planId;
    @Column(nullable = false)
    // Plan version number. Selecting newer revisions still needs event integration.
    private int revision;
    @Column(name = "plot_id", nullable = false)
    // A reference ID, not a relationship to a table owned by another service.
    private UUID plotId;
    @Column(nullable = false)
    private LocalDate date;
    @Column(precision = 20, scale = 8)
    // Preferred planned irrigation volume; it may be unknown.
    private BigDecimal grossM3;
    @Column(precision = 20, scale = 8)
    // Alternative crop-use estimate when gross volume is missing; shown explicitly.
    private BigDecimal cropUseM3;

    // Plain getters and setters expose the stored fields to our Java code.
    public UUID getId() { return id; }
    public UUID getPlanId() { return planId; }
    public void setPlanId(UUID planId) { this.planId = planId; }
    public int getRevision() { return revision; }
    public void setRevision(int revision) { this.revision = revision; }
    public UUID getPlotId() { return plotId; }
    public void setPlotId(UUID plotId) { this.plotId = plotId; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public BigDecimal getGrossM3() { return grossM3; }
    public void setGrossM3(BigDecimal grossM3) { this.grossM3 = grossM3; }
    public BigDecimal getCropUseM3() { return cropUseM3; }
    public void setCropUseM3(BigDecimal cropUseM3) { this.cropUseM3 = cropUseM3; }
}
