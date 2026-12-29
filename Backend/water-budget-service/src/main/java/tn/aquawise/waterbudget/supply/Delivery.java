package tn.aquawise.waterbudget.supply;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** A turn of water: expected first, then confirmed by the farmer. An unknown volume stays null, never 0. */
@Entity
@Table(name = "delivery")
public class Delivery {
    @Id public UUID id = UUID.randomUUID();
    @Column(nullable = false) public Long sourceId;
    @JsonIgnore @Column(nullable = false) public String ownerSub;
    @Column(nullable = false) public LocalDate expectedDate;
    @Column(precision = 20, scale = 4) public BigDecimal expectedVolumeM3;
    public LocalDate receivedDate;
    public java.time.Instant confirmedAt;
    @Column(precision = 20, scale = 4) public BigDecimal receivedVolumeM3;
    @Column(precision = 20, scale = 4) public BigDecimal durationMin;
    @Column(precision = 20, scale = 4) public BigDecimal flowLps;
    /** DECLARED, ESTIMATED or UNKNOWN. Null until the turn is received. */
    @Column(length = 20) public String volumeKind;

    /** The volume of a received turn: declared, or duration x flow, or unknown. */
    public void receive(LocalDate date, BigDecimal volume, BigDecimal minutes, BigDecimal flow) {
        if (!date.equals(receivedDate)) confirmedAt = java.time.Instant.now();
        receivedDate = date;
        durationMin = minutes;
        flowLps = flow;
        if (volume != null) {
            receivedVolumeM3 = volume;
            volumeKind = "DECLARED";
        } else if (minutes != null && flow != null) {
            receivedVolumeM3 = minutes.multiply(flow).multiply(new BigDecimal("0.06")); // 60 seconds, 1000 litres in a m3
            volumeKind = "ESTIMATED";
        } else {
            receivedVolumeM3 = null;
            volumeKind = "UNKNOWN";
        }
    }

    /** Days after the expected date. Negative when the water came early. */
    public long daysLate(LocalDate today) {
        if (receivedDate != null) return ChronoUnit.DAYS.between(expectedDate, receivedDate);
        return Math.max(0, ChronoUnit.DAYS.between(expectedDate, today));
    }

    public String status(LocalDate today) {
        return receivedDate != null ? "RECEIVED" : today.isAfter(expectedDate) ? "OVERDUE" : "EXPECTED";
    }
}
