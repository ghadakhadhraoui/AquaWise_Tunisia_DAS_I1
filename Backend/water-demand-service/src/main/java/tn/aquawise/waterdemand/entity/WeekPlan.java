package tn.aquawise.waterdemand.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.UUID;

/**
 * The identity of a weekly plan: one owner, one planting, one start date.
 * Each new calculation adds a revision (WeekEstimate); the plan id never changes.
 */
@Entity
@Table(name = "week_plan", uniqueConstraints = @UniqueConstraint(name = "uq_week_plan_identity",
        columnNames = {"owner_sub", "planting_id", "start_date"}))
public class WeekPlan {
    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "plan_id", length = 36)
    private UUID id;

    /** Keycloak subject as UTF-8 bytes, so that the comparison is exact (case-sensitive). */
    @Column(length = 1020, nullable = false)
    private byte[] ownerSub;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36, nullable = false)
    private UUID plantingId;

    private LocalDate startDate;
    private int latestRevision;

    /** Soft delete: set by DELETE, cleared when the plan is calculated again. The revisions stay saved. */
    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    private Instant deletedAt;

    protected WeekPlan() {}

    public UUID getId() { return id; }
    public UUID getPlantingId() { return plantingId; }
    public LocalDate getStartDate() { return startDate; }
    public int getLatestRevision() { return latestRevision; }
    public Instant getDeletedAt() { return deletedAt; }

    public boolean isDeleted() { return deletedAt != null; }
    public void markDeleted() { deletedAt = Instant.now().truncatedTo(ChronoUnit.MICROS); }
    public void restore() { deletedAt = null; }

    public String getOwnerSub() { return new String(ownerSub, StandardCharsets.UTF_8); }

    public boolean isOwnedBy(String owner) {
        return Arrays.equals(ownerSub, ownerKey(owner));
    }

    /** Raises the revision number and returns it. */
    public int nextRevision() {
        return ++latestRevision;
    }

    public static byte[] ownerKey(String owner) {
        return owner.getBytes(StandardCharsets.UTF_8);
    }
}
