package tn.aquawise.waterdemand.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tn.aquawise.waterdemand.calculator.SeasonInputs;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.UUID;

/**
 * One seasonal estimate that a farmer chose to save, with every input used. Its results are in SeasonalEstimateMonth.
 * After saving, only two things can change: the label (when a deleted estimate is saved again) and deletedAt.
 */
@Entity
@Table(name = "seasonal_estimate", uniqueConstraints = @UniqueConstraint(name = "uq_seasonal_estimate_content",
        columnNames = {"owner_sub", "fingerprint"}))
public class SeasonalEstimate {
    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID id;

    /** Keycloak subject as UTF-8 bytes, like in WeekPlan: the comparison is exact (case-sensitive). */
    @Column(length = 1020, nullable = false)
    private byte[] ownerSub;

    /** SHA-256 of the inputs and results. The unique key refuses the same estimate twice for one owner. */
    @Column(length = 64, nullable = false)
    private String fingerprint;

    @Column(length = 100)
    private String label;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36, nullable = false)
    private UUID plantingId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36, nullable = false)
    private UUID plotId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36, nullable = false)
    private UUID farmId;

    /** The requested period: first month (2027-07) and number of months. */
    @Column(length = 7, nullable = false)
    private String fromMonth;

    private int monthCount;

    // From MS3
    @Column(length = 100, nullable = false)
    private String cropCode;

    private int cropProfileVersion;

    @Column(nullable = false)
    private String kcSource;

    @Column(nullable = false)
    private LocalDate seasonFirstDay;

    @Column(nullable = false)
    private LocalDate seasonLastDay;

    // From MS1
    @Column(precision = 65, scale = 30, nullable = false)
    private BigDecimal areaM2;

    /** Null when the farmer did not declare it: then every gross volume is null too. */
    @Column(precision = 65, scale = 30)
    private BigDecimal efficiencyFraction;

    @Column(precision = 65, scale = 30, nullable = false)
    private BigDecimal latitude;

    @Column(precision = 65, scale = 30, nullable = false)
    private BigDecimal longitude;

    // From MS2
    @Column(nullable = false)
    private String climateProvider;

    private int climateFromYear;
    private int climateToYear;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(nullable = false)
    private Instant climateComputedAt;

    private boolean demoData;

    @Column(nullable = false)
    private String methodVersion;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(nullable = false)
    private Instant createdAt;

    /** Soft delete: set by DELETE, cleared when the same estimate is saved again. The rows stay in the database. */
    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    private Instant deletedAt;

    protected SeasonalEstimate() {}

    public SeasonalEstimate(String owner, String label, YearMonth fromMonth, int monthCount, SeasonInputs inputs,
                            String fingerprint) {
        id = UUID.randomUUID();
        ownerSub = WeekPlan.ownerKey(owner);
        this.label = label;
        this.fromMonth = fromMonth.toString();
        this.monthCount = monthCount;
        this.fingerprint = fingerprint;
        plantingId = inputs.plantingId();
        plotId = inputs.plotId();
        farmId = inputs.farmId();
        cropCode = inputs.cropCode();
        cropProfileVersion = inputs.cropProfileVersion();
        kcSource = inputs.kcSource();
        seasonFirstDay = inputs.seasonFirstDay();
        seasonLastDay = inputs.seasonLastDay();
        areaM2 = inputs.areaM2();
        efficiencyFraction = inputs.efficiencyFraction();
        latitude = inputs.latitude();
        longitude = inputs.longitude();
        climateProvider = inputs.climateProvider();
        climateFromYear = inputs.climateFromYear();
        climateToYear = inputs.climateToYear();
        climateComputedAt = inputs.climateComputedAt().truncatedTo(ChronoUnit.MICROS);
        demoData = inputs.demoData();
        methodVersion = WeekEstimate.METHOD_VERSION;
        createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public boolean isOwnedBy(String owner) { return Arrays.equals(ownerSub, WeekPlan.ownerKey(owner)); }

    public boolean isDeleted() { return deletedAt != null; }
    public void markDeleted() { deletedAt = Instant.now().truncatedTo(ChronoUnit.MICROS); }

    /** Brings a deleted estimate back. A new label replaces the old one; no label keeps it. */
    public void restore(String newLabel) {
        deletedAt = null;
        if (newLabel != null) {
            label = newLabel;
        }
    }

    public UUID getId() { return id; }
    public byte[] getOwnerSub() { return ownerSub.clone(); }
    public String getFingerprint() { return fingerprint; }
    public String getLabel() { return label; }
    public UUID getPlantingId() { return plantingId; }
    public UUID getPlotId() { return plotId; }
    public UUID getFarmId() { return farmId; }
    public String getFromMonth() { return fromMonth; }
    public int getMonthCount() { return monthCount; }
    public String getCropCode() { return cropCode; }
    public int getCropProfileVersion() { return cropProfileVersion; }
    public String getKcSource() { return kcSource; }
    public LocalDate getSeasonFirstDay() { return seasonFirstDay; }
    public LocalDate getSeasonLastDay() { return seasonLastDay; }
    public BigDecimal getAreaM2() { return areaM2; }
    public BigDecimal getEfficiencyFraction() { return efficiencyFraction; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public String getClimateProvider() { return climateProvider; }
    public int getClimateFromYear() { return climateFromYear; }
    public int getClimateToYear() { return climateToYear; }
    public Instant getClimateComputedAt() { return climateComputedAt; }
    public boolean isDemoData() { return demoData; }
    public String getMethodVersion() { return methodVersion; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDeletedAt() { return deletedAt; }
}
