package tn.aquawise.waterdemand.weekly;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "daily_estimate", uniqueConstraints = @UniqueConstraint(columnNames = {"week_id", "estimate_date"}))
class DailyEstimate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    UUID weekId;

    LocalDate estimateDate;

    @Column(precision = 65, scale = 30)
    BigDecimal et0Mm;

    @Column(precision = 65, scale = 30)
    BigDecimal kc;

    @Column(precision = 65, scale = 30)
    BigDecimal rainMm;

    @Column(precision = 65, scale = 30)
    BigDecimal etcMm;

    @Column(precision = 65, scale = 30)
    BigDecimal cropUseM3;

    @Column(precision = 65, scale = 30)
    BigDecimal grossM3;

    protected DailyEstimate() {}

    DailyEstimate(UUID weekId, WeeklyPlan.Day day) {
        this.weekId = weekId;
        estimateDate = day.date();
        et0Mm = day.et0Mm();
        kc = day.kc();
        rainMm = day.rainMm();
        etcMm = day.etcMm();
        cropUseM3 = day.cropUseM3();
        grossM3 = day.grossM3();
    }

    WeeklyPlan.Day toDay() {
        return new WeeklyPlan.Day(estimateDate, WeeklyPlanStore.decimal(et0Mm), WeeklyPlanStore.decimal(kc),
                WeeklyPlanStore.decimal(rainMm), WeeklyPlanStore.decimal(etcMm), WeeklyPlanStore.decimal(cropUseM3),
                WeeklyPlanStore.decimal(grossM3), grossM3 == null ? "UNKNOWN" : "ESTIMATED");
    }
}
