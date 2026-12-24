package tn.aquawise.environment;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class EnvironmentService {
    private static final String DEMO_NOTICE = "Synthetic in-memory demonstration data; not measurements, "
            + "live forecasts or a real soil dataset.";
    private final Map<UUID, EnvironmentResponse> demonstrationData;

    public EnvironmentService() {
        UUID firstPlot = UUID.fromString("11111111-1111-4111-8111-111111111111");
        UUID secondPlot = UUID.fromString("22222222-2222-4222-8222-222222222222");
        // Every value, plot identifier, source and timestamp below is a demonstration fixture.
        demonstrationData = Map.of(
                firstPlot, new EnvironmentResponse(firstPlot, true, DEMO_NOTICE,
                        new WeatherSnapshot(firstPlot, Instant.parse("2026-11-30T09:00:00Z"),
                                new BigDecimal("4.2"), "DEMO_WEATHER_FIXTURE", new BigDecimal("36.5"),
                                new BigDecimal("38"), new BigDecimal("24"), new BigDecimal("54"),
                                new BigDecimal("28"), java.time.LocalDate.parse("2026-11-30")),
                        new ClimateSummary(firstPlot, 11, new BigDecimal("35.0"), "DEMO_CLIMATE_FIXTURE",
                                Instant.parse("2026-11-01T00:00:00Z")),
                        new SoilObservation(firstPlot, "MEDIUM", new BigDecimal("7.2"), "DEMO_DATASET_FIXTURE",
                                Instant.parse("2026-11-15T00:00:00Z"))),
                secondPlot, new EnvironmentResponse(secondPlot, true, DEMO_NOTICE,
                        new WeatherSnapshot(secondPlot, Instant.parse("2026-11-30T10:00:00Z"),
                                new BigDecimal("3.1"), "DEMO_WEATHER_FIXTURE", new BigDecimal("18.5"),
                                new BigDecimal("22"), new BigDecimal("2.5"), new BigDecimal("14"),
                                new BigDecimal("62"), java.time.LocalDate.parse("2026-11-30")),
                        new ClimateSummary(secondPlot, 11, new BigDecimal("48.0"), "DEMO_CLIMATE_FIXTURE",
                                Instant.parse("2026-11-01T00:00:00Z")),
                        new SoilObservation(secondPlot, "LIGHT", new BigDecimal("6.8"), "DEMO_DATASET_FIXTURE",
                                Instant.parse("2026-11-16T00:00:00Z"))));
    }

    public EnvironmentResponse findByPlotId(UUID plotId) {
        EnvironmentResponse response = demonstrationData.get(plotId);
        if (response == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown demonstration plot");
        }
        return response;
    }

    public record EnvironmentResponse(UUID plotId, boolean demoData, String notice,
                                      WeatherSnapshot weatherSnapshot, ClimateSummary climateSummary,
                                      SoilObservation soilObservation) {
    }
}
