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
import tn.aquawise.waterdemand.calculator.SeasonMonth;
import tn.aquawise.waterdemand.dto.request.SeasonScenario;

import java.math.BigDecimal;
import java.util.UUID;

/** One month of one scenario of a saved seasonal estimate. Never changed after saving. */
@Entity
@Table(name = "seasonal_estimate_month", uniqueConstraints = @UniqueConstraint(
        name = "uq_seasonal_estimate_month", columnNames = {"estimate_id", "scenario", "estimate_month"}))
public class SeasonalEstimateMonth {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36, nullable = false)
    private UUID estimateId;

    /** LOW, TYPICAL or HIGH, saved as text. */
    @Column(length = 10, nullable = false)
    private String scenario;

    /** For example 2027-07. */
    @Column(length = 7, nullable = false)
    private String estimateMonth;

    private int daysInMonth;
    private int seasonDays;

    /** The total of the whole month in past years, as MS2 gave it. */
    @Column(precision = 65, scale = 30, nullable = false)
    private BigDecimal pastMonthEt0Mm;

    @Column(precision = 65, scale = 30, nullable = false)
    private BigDecimal et0Mm;

    @Column(precision = 65, scale = 30, nullable = false)
    private BigDecimal meanKc;

    @Column(precision = 65, scale = 30, nullable = false)
    private BigDecimal etcMm;

    @Column(precision = 65, scale = 30, nullable = false)
    private BigDecimal cropUseM3;

    @Column(precision = 65, scale = 30)
    private BigDecimal grossM3;

    protected SeasonalEstimateMonth() {}

    public SeasonalEstimateMonth(UUID estimateId, SeasonMonth month) {
        this.estimateId = estimateId;
        scenario = month.scenario().name();
        estimateMonth = month.month().toString();
        daysInMonth = month.month().lengthOfMonth();
        seasonDays = month.seasonDays();
        pastMonthEt0Mm = month.pastMonthEt0Mm();
        et0Mm = month.et0Mm();
        meanKc = month.meanKc();
        etcMm = month.etcMm();
        cropUseM3 = month.cropUseM3();
        grossM3 = month.grossM3();
    }

    public UUID getEstimateId() { return estimateId; }
    public SeasonScenario getScenario() { return SeasonScenario.valueOf(scenario); }
    public String getEstimateMonth() { return estimateMonth; }
    public int getDaysInMonth() { return daysInMonth; }
    public int getSeasonDays() { return seasonDays; }
    public BigDecimal getPastMonthEt0Mm() { return pastMonthEt0Mm; }
    public BigDecimal getEt0Mm() { return et0Mm; }
    public BigDecimal getMeanKc() { return meanKc; }
    public BigDecimal getEtcMm() { return etcMm; }
    public BigDecimal getCropUseM3() { return cropUseM3; }
    public BigDecimal getGrossM3() { return grossM3; }
}
