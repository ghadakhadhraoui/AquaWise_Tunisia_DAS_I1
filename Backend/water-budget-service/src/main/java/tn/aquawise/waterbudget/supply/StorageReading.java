package tn.aquawise.waterbudget.supply;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A level typed by the farmer. DECLARED, never "measured". */
@Entity
@Table(name = "storage_reading")
public class StorageReading {
    @Id public UUID id = UUID.randomUUID();
    @Column(nullable = false) public Long sourceId;
    @Column(nullable = false) public Instant readAt;
    @Column(nullable = false, precision = 20, scale = 4) public BigDecimal volumeM3;

    protected StorageReading() {}
    public StorageReading(Long sourceId, Instant readAt, BigDecimal volumeM3) {
        this.sourceId = sourceId; this.readAt = readAt; this.volumeM3 = volumeM3;
    }
    public String getKind() { return "DECLARED"; }
}
