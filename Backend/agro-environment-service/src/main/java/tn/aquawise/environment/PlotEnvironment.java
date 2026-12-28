package tn.aquawise.environment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** Weather, climate and soil of one plot: labelled fixtures for a demonstration farm, Open-Meteo for a real plot. */
@Service
public class PlotEnvironment {
    private static final Logger LOG = LoggerFactory.getLogger(PlotEnvironment.class);
    private final EnvironmentService fixtures;
    private final FarmDirectory farms;
    private final OpenMeteoClient provider;
    private final ClimateService climate;
    private final SoilService soils;

    PlotEnvironment(EnvironmentService fixtures, FarmDirectory farms, OpenMeteoClient provider, ClimateService climate,
                    SoilService soils) {
        this.fixtures = fixtures;
        this.farms = farms;
        this.provider = provider;
        this.climate = climate;
        this.soils = soils;
    }

    public EnvironmentService.EnvironmentResponse find(UUID plotId) {
        var place = farms.findByPlotId(plotId);
        return place.demoData() ? fixtures.findByPlotId(plotId) : real(place, typicalMonth(place));
    }

    /** The values used by weather conditions: no climate, because no condition needs it. */
    public EnvironmentService.EnvironmentResponse observations(UUID plotId) {
        var place = farms.findByPlotId(plotId);
        return place.demoData() ? fixtures.findByPlotId(plotId) : real(place, null);
    }

    private EnvironmentService.EnvironmentResponse real(FarmDirectory.FarmReference place, ClimateSummary climate) {
        var now = provider.now(place.latitude(), place.longitude());
        var today = now.daily();
        LocalDate date = today.time().get(0);
        var weather = new WeatherSnapshot(place.plotId(), Instant.now(), first(today.et0Mm()), "Open-Meteo",
                now.current().temperatureC(), first(today.temperatureC()), first(today.rainMm()),
                now.current().windSpeedKmh(), now.current().humidityPercent(), date);
        return new EnvironmentService.EnvironmentResponse(place.plotId(), false,
                "Weather from Open-Meteo and soil from ISRIC SoilGrids: estimates of models, not measurements on the plot. "
                        + "Only a laboratory can measure your soil.",
                weather, climate,
                soils.find(place.plotId(), place.latitude(), place.longitude()));
    }

    /** The weather stays useful when the archive is slow or down. */
    private ClimateSummary typicalMonth(FarmDirectory.FarmReference place) {
        int month = LocalDate.now(ZoneId.of("Africa/Tunis")).getMonthValue();
        try {
            var past = climate.historical(place.latitude(), place.longitude(), month, month);
            return new ClimateSummary(place.plotId(), month, past.months().get(0).rainTypicalMm(),
                    past.provider() + " " + past.fromYear() + "-" + past.toYear(), past.computedAt());
        } catch (WeatherUnavailableException error) {
            LOG.warn("Climate summary not available: {}", error.getMessage());
            return new ClimateSummary(place.plotId(), month, null, "UNKNOWN", null);
        }
    }

    private static BigDecimal first(List<BigDecimal> values) {
        return values == null || values.isEmpty() ? null : values.get(0);
    }
}
