package tn.aquawise.waterbudget.model;

import jakarta.persistence.*;

@Entity
@Table(name = "water_sources")
public class WaterSource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String type;
    private String region;
    // In the table, 0 means that the capacity is unknown.
    private double capacityM3;
    private double currentLevelM3;
    /** The farmer from the token, never from the request body. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String ownerSub;
    /** One source per farm. Null for a source that is not linked to a farm of MS1. */
    @Column(unique = true)
    private java.util.UUID farmId;
    /** Null in rows saved before this column: they are basins. */
    private Boolean hasStorage;
    private Double flowLps;

    public WaterSource() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public Double getCapacityM3() { return isHasStorage() && capacityM3 > 0 ? capacityM3 : null; }
    public void setCapacityM3(Double capacityM3) { this.capacityM3 = capacityM3 == null ? 0 : capacityM3; }
    public Double getCurrentLevelM3() { return isHasStorage() ? currentLevelM3 : null; }
    public void setCurrentLevelM3(Double currentLevelM3) { this.currentLevelM3 = currentLevelM3 == null ? 0 : currentLevelM3; }
    public String getOwnerSub() { return ownerSub; }
    public void setOwnerSub(String ownerSub) { this.ownerSub = ownerSub; }
    public java.util.UUID getFarmId() { return farmId; }
    public void setFarmId(java.util.UUID farmId) { this.farmId = farmId; }
    public boolean isHasStorage() { return hasStorage == null || hasStorage; }
    public void setHasStorage(Boolean hasStorage) { this.hasStorage = hasStorage; }
    public Double getFlowLps() { return flowLps; }
    public void setFlowLps(Double flowLps) { this.flowLps = flowLps; }
}