package tn.aquawise.journal;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

// JPA saves each instance as one row in the irrigation_record table.
@Entity
public class IrrigationRecord {
    @com.fasterxml.jackson.annotation.JsonIgnore
    java.time.Instant recordedAt;

    @PrePersist
    void stamp() { recordedAt = java.time.Instant.now(); }

    // The server generates the primary key. READ_ONLY also hides it from Swagger input.
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    private UUID id;

    @Column(nullable = false)
    // Required external plot ID; PlotAccessService checks ownership with MS1.
    private UUID plotId;

    @Column(nullable = false)
    // Calendar date only, without hours or a time zone.
    private LocalDate date;

    @Column(precision = 20, scale = 8)
    // Decimal cubic metres. Null means unknown; zero means a known zero amount.
    // IrrigationRecordRequest validates input; precision/scale define storage.
    private BigDecimal volumeM3;

    @Column(precision = 9, scale = 3)
    // Optional irrigation time, used to estimate volume when flow is also known.
    private BigDecimal durationMin;

    @Column(precision = 9, scale = 3)
    // Optional litres per second. Negative quantities are rejected by validation.
    private BigDecimal flowLps;

    @Column(length = 500)
    // A short farmer comment, limited to 500 characters in input and storage.
    private String note;

    @Column(nullable = false)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Schema(accessMode = Schema.AccessMode.READ_ONLY)
    // Chosen by the service: DECLARED, ESTIMATED or UNKNOWN; not trusted from JSON.
    private String volumeKind;

    // Getters read private fields; setters let Spring and the service fill them in.
    public UUID getId() { return id; }
    public UUID getPlotId() { return plotId; }
    public void setPlotId(UUID plotId) { this.plotId = plotId; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public BigDecimal getVolumeM3() { return volumeM3; }
    public void setVolumeM3(BigDecimal volumeM3) { this.volumeM3 = volumeM3; }
    public BigDecimal getDurationMin() { return durationMin; }
    public void setDurationMin(BigDecimal durationMin) { this.durationMin = durationMin; }
    public BigDecimal getFlowLps() { return flowLps; }
    public void setFlowLps(BigDecimal flowLps) { this.flowLps = flowLps; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getVolumeKind() { return volumeKind; }
    public void setVolumeKind(String volumeKind) { this.volumeKind = volumeKind; }
}
