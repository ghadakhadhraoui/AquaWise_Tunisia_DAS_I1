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
    public EnvironmentResponse findByPlotId(UUID id) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown plot");
    }

    public record EnvironmentResponse(UUID plotId, boolean demoData, String notice,
                                      WeatherSnapshot weatherSnapshot, ClimateSummary climateSummary,
                                      SoilObservation soilObservation) {
    }
}
