package tn.aquawise.environment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Daily weather, for MS4 (called directly, without the Gateway) and for the AquaWise site. */
@RestController
public class DailyWeatherController {
    private final DailyWeatherService service;
    private final DemoFarmService farms;

    public DailyWeatherController(DailyWeatherService service, DemoFarmService farms) {
        this.service = service;
        this.farms = farms;
    }

    @GetMapping("/internal/weather/daily")
    public DailyWeather daily(@RequestParam("lat") BigDecimal latitude,
                              @RequestParam("lon") BigDecimal longitude,
                              @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                              @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.find(latitude, longitude, from, to);
    }

    @Operation(tags = {"Environment"}, summary = "Get the 7-day forecast for a farm",
            description = "Real Open-Meteo forecast, or demonstration data when demoData is true.",
            servers = @Server(url = "/ms2"))
    @GetMapping("/api/v1/environment/farms/{farmId}/forecast")
    public DailyWeather farmForecast(@PathVariable("farmId") UUID farmId) {
        var farm = farms.findById(farmId);
        return service.nextDays(farm.latitude(), farm.longitude(), 7);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError invalidRequest(IllegalArgumentException error) {
        return new ApiError("INVALID_WEATHER_REQUEST", error.getMessage(), List.of());
    }

    @ExceptionHandler(WeatherUnavailableException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ApiError weatherUnavailable(WeatherUnavailableException error) {
        return new ApiError("WEATHER_UNAVAILABLE", error.getMessage(), List.of());
    }

    /** Error format shared by the team. */
    public record ApiError(String code, String message, List<String> missing) { }
}
