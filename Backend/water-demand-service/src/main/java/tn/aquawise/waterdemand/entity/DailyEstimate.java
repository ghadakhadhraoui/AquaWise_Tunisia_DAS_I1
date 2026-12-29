package tn.aquawise.waterdemand.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tn.aquawise.waterdemand.dto.response.WeeklyPlanResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** One day of one revision of a weekly plan. */
@Entity
@Table(name = "daily_estimate", uniqueConstraints = @UniqueConstraint(columnNames = {"week_id", "estimate_date"}))
public class DailyEstimate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID weekId;

    private LocalDate estimateDate;

    @Column(precision = 65, scale = 30)
    private BigDecimal et0Mm;

    @Column(precision = 65, scale = 30)
    private BigDecimal kc;

    @Column(precision = 65, scale = 30)
    private BigDecimal rainMm;

    @Column(precision = 65, scale = 30)
    private BigDecimal etcMm;

    @Column(precision = 65, scale = 30)
    private BigDecimal cropUseM3;

    @Column(precision = 65, scale = 30)
    private BigDecimal grossM3;

    protected DailyEstimate() {}

    public DailyEstimate(UUID weekId, WeeklyPlanResponse.Day day) {
        this.weekId = weekId;
        estimateDate = day.date();
        et0Mm = day.et0Mm();
        kc = day.kc();
        rainMm = day.rainMm();
        etcMm = day.etcMm();
        cropUseM3 = day.cropUseM3();
        grossM3 = day.grossM3();
    }

    public Long getId() { return id; }
    public UUID getWeekId() { return weekId; }
    public LocalDate getEstimateDate() { return estimateDate; }
    public BigDecimal getEt0Mm() { return et0Mm; }
    public BigDecimal getKc() { return kc; }
    public BigDecimal getRainMm() { return rainMm; }
    public BigDecimal getEtcMm() { return etcMm; }
    public BigDecimal getCropUseM3() { return cropUseM3; }
    public BigDecimal getGrossM3() { return grossM3; }
}
