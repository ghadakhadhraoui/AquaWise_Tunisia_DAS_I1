package tn.aquawise.waterdemand.weekly;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "water_plan")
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
