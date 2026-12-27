package tn.aquawise.waterdemand.weekly;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "week_plan", uniqueConstraints = @UniqueConstraint(name = "uq_week_plan_identity",
        columnNames = {"owner_sub", "planting_id", "start_date"}))
class PlanIdentity {
    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "plan_id", length = 36)
    UUID id;

    @Column(length = 1020, nullable = false)
    byte[] ownerSub;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36, nullable = false)
    UUID plantingId;

    LocalDate startDate;
    int latestRevision;

    protected PlanIdentity() {}
}
