package tn.aquawise.waterdemand.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

/** One saved day of water for one plot (POST /api/v1/water-plans). */
@Entity
@Table(name = "water_plan")
public class WaterPlan {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID plotId;
    private LocalDate date;
    private double cropUseM3;
    private double grossM3;
    private Double et0Mm;

    /** MANUAL, or the weather provider used by MS2. */
    private String et0Source;

    private Boolean staleWeather;
    private Boolean demoWeather;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getPlotId() { return plotId; }
    public void setPlotId(UUID plotId) { this.plotId = plotId; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public double getCropUseM3() { return cropUseM3; }
    public void setCropUseM3(double cropUseM3) { this.cropUseM3 = cropUseM3; }

    public double getGrossM3() { return grossM3; }
    public void setGrossM3(double grossM3) { this.grossM3 = grossM3; }

    public Double getEt0Mm() { return et0Mm; }
    public void setEt0Mm(Double et0Mm) { this.et0Mm = et0Mm; }

    public String getEt0Source() { return et0Source; }
    public void setEt0Source(String et0Source) { this.et0Source = et0Source; }

    public Boolean getStaleWeather() { return staleWeather; }
    public void setStaleWeather(Boolean staleWeather) { this.staleWeather = staleWeather; }

    public Boolean getDemoWeather() { return demoWeather; }
    public void setDemoWeather(Boolean demoWeather) { this.demoWeather = demoWeather; }
}
