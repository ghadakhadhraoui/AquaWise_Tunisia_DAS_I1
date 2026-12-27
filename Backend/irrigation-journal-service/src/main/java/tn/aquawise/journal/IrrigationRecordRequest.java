package tn.aquawise.journal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

// Input DTO shared by POST and PUT. It has no database ID or server-chosen volumeKind.
public class IrrigationRecordRequest {
    @NotNull
    @Schema(example = "c41d0000-0000-4000-8000-000000000007", description = "Replace with your plot UUID from Live irrigation.")
    private UUID plotId;

    @NotNull
    @Schema(example = "2026-12-09")
    private LocalDate date;

    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    @Schema(example = "36", description = "Declared cubic metres; omit to use minutes and flow.")
    private BigDecimal volumeM3;

    @PositiveOrZero
    @Digits(integer = 6, fraction = 3)
    @Schema(example = "120", description = "Minutes; alone they leave volume unknown.")
    private BigDecimal durationMin;

    @PositiveOrZero
    @Digits(integer = 6, fraction = 3)
    @Schema(example = "5", description = "Litres per second, used only with minutes.")
    private BigDecimal flowLps;

    @Size(max = 500)
    @Schema(example = "Morning irrigation")
    private String note;

    public UUID getPlotId() { return plotId; }
    public void setPlotId(UUID plotId) { this.plotId = plotId; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public BigDecimal getVolumeM3() { return volumeM3; }
    public void setVolumeM3(BigDecimal volumeM3) { this.volumeM3 = volumeM3; }
    public BigDecimal getDurationMin() { return durationMin; }
    public void setDurationMin(BigDecimal durationMin) { this.durationMin = durationMin; }
    public BigDecimal getFlowLps() { return flowLps; }
    public void setFlowLps(BigDecimal flowLps) { this.flowLps = flowLps; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
