package tn.aquawise.waterdemand.weekly;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "week_estimate", uniqueConstraints = @UniqueConstraint(columnNames = {"plan_id", "revision"}))
class WeekEstimate {
    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    UUID id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    UUID planId;

    int revision;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    UUID plotId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    UUID farmId;

    LocalDate endDate;

    @Column(precision = 65, scale = 30)
    BigDecimal areaM2;

    @Column(precision = 65, scale = 30)
    BigDecimal efficiencyFraction;

    String cropCode;
    int cropProfileVersion;
    String weatherProvider;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    Instant weatherFetchedAt;

    boolean weatherStale;
    String methodVersion;
    /** Its row in plan_event says whether MS5 and MS6 were told. */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    UUID eventId;

    boolean demoData;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    Instant createdAt;

    protected WeekEstimate() {}

    WeekEstimate(PlanIdentity plan, LocalDate endDate, WeeklyPlanProvider.Planting planting,
                 WeeklyPlan.Inputs inputs, boolean demoData) {
        id = UUID.randomUUID();
        planId = plan.id;
        revision = plan.latestRevision;
        plotId = planting.plotId();
        farmId = planting.farmId();
        this.endDate = endDate;
        areaM2 = inputs.areaM2();
        efficiencyFraction = inputs.efficiencyFraction();
        cropCode = inputs.cropCode();
        cropProfileVersion = inputs.cropProfileVersion();
        weatherProvider = inputs.weatherProvider();
        weatherFetchedAt = inputs.weatherFetchedAt().truncatedTo(ChronoUnit.MICROS);
        weatherStale = inputs.weatherStale();
        methodVersion = "fao56-single-kc-v1";
        this.demoData = demoData;
        createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
