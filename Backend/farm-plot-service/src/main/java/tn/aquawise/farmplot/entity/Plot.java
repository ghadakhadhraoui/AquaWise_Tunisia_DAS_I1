
package tn.aquawise.farmplot.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "plots")
public class Plot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 36)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "farm_id", nullable = false)
    private Farm farm;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal areaM2;

    @Column(precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(precision = 9, scale = 6)
    private BigDecimal longitude;

    @Enumerated(EnumType.STRING)
    private IrrigationMethod irrigationMethod;

    @Column(precision = 7, scale = 6)
    private BigDecimal efficiencyFraction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EfficiencyKind efficiencyKind = EfficiencyKind.UNKNOWN;

    @Column(precision = 12, scale = 3)
    private BigDecimal flowLps;

    @Column(nullable = false)
    private boolean archived = false;

    // Enums

    public enum IrrigationMethod {
        DRIP,
        SPRINKLER,
        SURFACE,
        OTHER
    }

    public enum EfficiencyKind {
        DECLARED,
        UNKNOWN
    }

    // Constructor

    public Plot() {
    }

    // Maintain efficiency consistency

    @PrePersist
    @PreUpdate
    public void updateEfficiencyKind() {
        efficiencyKind = efficiencyFraction == null
                ? EfficiencyKind.UNKNOWN
                : EfficiencyKind.DECLARED;
    }

    // Getters and setters

    public UUID getId() {
        return id;
    }

    public Farm getFarm() {
        return farm;
    }

    public void setFarm(Farm farm) {
        this.farm = farm;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getAreaM2() {
        return areaM2;
    }

    public void setAreaM2(BigDecimal areaM2) {
        this.areaM2 = areaM2;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public void setLatitude(BigDecimal latitude) {
        this.latitude = latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public void setLongitude(BigDecimal longitude) {
        this.longitude = longitude;
    }

    public IrrigationMethod getIrrigationMethod() {
        return irrigationMethod;
    }

    public void setIrrigationMethod(IrrigationMethod irrigationMethod) {
        this.irrigationMethod = irrigationMethod;
    }

    public BigDecimal getEfficiencyFraction() {
        return efficiencyFraction;
    }

    public void setEfficiencyFraction(BigDecimal efficiencyFraction) {
        this.efficiencyFraction = efficiencyFraction;
        updateEfficiencyKind();
    }

    public EfficiencyKind getEfficiencyKind() {
        return efficiencyKind;
    }

    public BigDecimal getFlowLps() {
        return flowLps;
    }

    public void setFlowLps(BigDecimal flowLps) {
        this.flowLps = flowLps;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }
}
