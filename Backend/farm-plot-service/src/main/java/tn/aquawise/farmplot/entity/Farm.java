package tn.aquawise.farmplot.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "farms")
public class Farm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "public_id", unique = true, length = 36)
    private UUID publicId;

    // Keycloak user identifier
    @JsonIgnore
    @Column(name = "owner_sub", length = 255)
    private String ownerSub;

    @Column(nullable = false)
    private String name;

    private String location;

    @Column(precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "area_m2", precision = 15, scale = 2)
    private BigDecimal areaM2;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    public Farm() {
    }

    public Farm(String name, String location, Double areaHectares) {
        this.name = name;
        this.location = location;
        setAreaHectares(areaHectares);
    }

    @PrePersist
    public void prePersist() {

        if (publicId == null) {
            publicId = UUID.randomUUID();
        }

        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public UUID getPublicId() {
        return publicId;
    }

    public String getOwnerSub() {
        return ownerSub;
    }

    public void setOwnerSub(String ownerSub) {
        this.ownerSub = ownerSub;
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

    public BigDecimal getAreaM2() {
        return areaM2;
    }

    public void setAreaM2(BigDecimal areaM2) {
        this.areaM2 = areaM2;
    }

    // Compatibility with the legacy Farm API

    public Double getAreaHectares() {
        return areaM2 == null
                ? null
                : areaM2.movePointLeft(4).doubleValue();
    }

    public void setAreaHectares(Double areaHectares) {

        if (areaHectares != null && !Double.isFinite(areaHectares)) {
            throw new IllegalArgumentException("Invalid farm area");
        }

        this.areaM2 = areaHectares == null
                ? null
                : BigDecimal.valueOf(areaHectares).movePointRight(4);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}