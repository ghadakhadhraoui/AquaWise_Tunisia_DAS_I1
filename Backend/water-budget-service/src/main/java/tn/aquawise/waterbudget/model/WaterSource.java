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
    private double capacityM3;
    private double currentLevelM3;

    public WaterSource() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public double getCapacityM3() { return capacityM3; }
    public void setCapacityM3(double capacityM3) { this.capacityM3 = capacityM3; }
    public double getCurrentLevelM3() { return currentLevelM3; }
    public void setCurrentLevelM3(double currentLevelM3) { this.currentLevelM3 = currentLevelM3; }
}