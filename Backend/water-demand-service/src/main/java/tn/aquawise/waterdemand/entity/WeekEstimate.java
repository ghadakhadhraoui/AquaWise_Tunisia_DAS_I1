package tn.aquawise.waterdemand.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tn.aquawise.waterdemand.dto.response.WeeklyPlanResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** One revision of a weekly plan, with the inputs used for the calculation. Never changed after saving. */
@Entity
@Table(name = "week_estimate", uniqueConstraints = @UniqueConstraint(columnNames = {"plan_id", "revision"}))
public class WeekEstimate {
    public static final String METHOD_VERSION = "fao56-single-kc-v1";

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID planId;

    private int revision;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID plotId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID farmId;

    private LocalDate endDate;

    @Column(precision = 65, scale = 30)
    private BigDecimal areaM2;

    @Column(precision = 65, scale = 30)
    private BigDecimal efficiencyFraction;

    private String cropCode;
    private int cropProfileVersion;
    private String weatherProvider;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    private Instant weatherFetchedAt;

    private boolean weatherStale;
    private String methodVersion;

    /** Its row in plan_event says whether MS5 and MS6 were told. */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID eventId;

    private boolean demoData;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    private Instant createdAt;

    protected WeekEstimate() {}

    public WeekEstimate(WeekPlan plan, LocalDate endDate, UUID plotId, UUID farmId,
                        WeeklyPlanResponse.Inputs inputs, boolean demoData) {
        id = UUID.randomUUID();
        planId = plan.getId();
        revision = plan.getLatestRevision();
        this.plotId = plotId;
        this.farmId = farmId;
        this.endDate = endDate;
        areaM2 = inputs.areaM2();
        efficiencyFraction = inputs.efficiencyFraction();
        cropCode = inputs.cropCode();
        cropProfileVersion = inputs.cropProfileVersion();
        weatherProvider = inputs.weatherProvider();
        weatherFetchedAt = inputs.weatherFetchedAt().truncatedTo(ChronoUnit.MICROS);
        weatherStale = inputs.weatherStale();
        methodVersion = METHOD_VERSION;
        this.demoData = demoData;
        createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() { return id; }
    public UUID getPlanId() { return planId; }
    public int getRevision() { return revision; }
    public UUID getPlotId() { return plotId; }
    public UUID getFarmId() { return farmId; }
    public LocalDate getEndDate() { return endDate; }
    public BigDecimal getAreaM2() { return areaM2; }
    public BigDecimal getEfficiencyFraction() { return efficiencyFraction; }
    public String getCropCode() { return cropCode; }
    public int getCropProfileVersion() { return cropProfileVersion; }
    public String getWeatherProvider() { return weatherProvider; }
    public Instant getWeatherFetchedAt() { return weatherFetchedAt; }
    public boolean isWeatherStale() { return weatherStale; }
    public String getMethodVersion() { return methodVersion; }
    public UUID getEventId() { return eventId; }
    public boolean isDemoData() { return demoData; }
    public Instant getCreatedAt() { return createdAt; }

    public void setEventId(UUID eventId) { this.eventId = eventId; }
}
