
package tn.aquawise.farmplot.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "farms")
public class Farm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=255)
    private String name;

    @Column(nullable = false)
    @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=255)
    private String location;

    @Column(nullable = false)
    @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive
    private Double areaHectares;

    @Column(updatable = false)
    private java.util.UUID farmUuid;
    @Column(updatable = false)
    private String ownerSub;
    public java.util.UUID getFarmUuid() { return farmUuid; }
    public String getOwnerSub() { return ownerSub; }
    public void assignOwner(String subject) {
        ownerSub = subject;
        farmUuid = java.util.UUID.randomUUID();
    }

    public Farm() {
    }

    public Farm(String name, String location, Double areaHectares) {
        this.name = name;
        this.location = location;
        this.areaHectares = areaHectares;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public Double getAreaHectares() {
        return areaHectares;
    }

    public void setAreaHectares(Double areaHectares) {
        this.areaHectares = areaHectares;
    }
}
