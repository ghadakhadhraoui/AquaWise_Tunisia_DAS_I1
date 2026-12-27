package tn.aquawise.environment.alerts;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.servers.Server;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.environment.WeatherUnavailableException;

import java.net.URI;
import java.util.*;

@RestController
@Profile({"dev", "docker"})
@RequestMapping("/api/v1/environment/farms/{farmId}")
public class ForecastAlertController {
    private final ForecastAlertService service;

    public ForecastAlertController(ForecastAlertService service) { this.service = service; }

    @PostMapping("/forecast-alerts")
    @Operation(tags = {"Forecast alerts"}, summary = "Create a forecast alert", servers = @Server(url = "/ms2"))
    public ResponseEntity<ForecastAlert> create(@PathVariable("farmId") UUID farmId,
                                                @Valid @RequestBody ForecastAlertService.AlertRequest request) {
        ForecastAlert alert = service.create(farmId, request);
        return ResponseEntity.created(URI.create("/api/v1/environment/farms/" + farmId + "/forecast-alerts/" + alert.id))
                .body(alert);
    }

    @GetMapping("/forecast-alerts")
    @Operation(tags = {"Forecast alerts"}, summary = "List the forecast alerts of a farm", servers = @Server(url = "/ms2"))
    public List<ForecastAlert> list(@PathVariable("farmId") UUID farmId) { return service.list(farmId); }

    @GetMapping("/forecast-alerts/{id}")
    @Operation(tags = {"Forecast alerts"}, summary = "Get one forecast alert", servers = @Server(url = "/ms2"))
    public ForecastAlert get(@PathVariable("farmId") UUID farmId, @PathVariable("id") UUID id) {
        return service.get(farmId, id);
    }

    @PutMapping("/forecast-alerts/{id}")
    @Operation(tags = {"Forecast alerts"}, summary = "Update a forecast alert", servers = @Server(url = "/ms2"))
    public ForecastAlert update(@PathVariable("farmId") UUID farmId, @PathVariable("id") UUID id,
                                @Valid @RequestBody ForecastAlertService.AlertRequest request) {
        return service.update(farmId, id, request);
    }

    @DeleteMapping("/forecast-alerts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(tags = {"Forecast alerts"}, summary = "Delete a forecast alert", servers = @Server(url = "/ms2"))
    public void delete(@PathVariable("farmId") UUID farmId, @PathVariable("id") UUID id) { service.delete(farmId, id); }

    @GetMapping("/forecast-risks")
    @Operation(tags = {"Forecast alerts"}, summary = "Compare the alerts with the next 7 days (read-only)", servers = @Server(url = "/ms2"))
    public ForecastAlertService.Report report(@PathVariable("farmId") UUID farmId) { return service.report(farmId); }

    @PostMapping("/forecast-risks/check")
    @Operation(tags = {"Forecast alerts"}, summary = "Check the next 7 days and notify about new risks", servers = @Server(url = "/ms2"))
    public ForecastAlertService.Report check(@PathVariable("farmId") UUID farmId) { return service.check(farmId); }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> applicationError(ResponseStatusException error) {
        return problem(error.getStatusCode(), Objects.requireNonNullElse(error.getReason(), "Request failed"));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> invalidThreshold(IllegalArgumentException error) {
        return problem(HttpStatus.BAD_REQUEST, error.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> validation(MethodArgumentNotValidException error) {
        return problem(HttpStatus.BAD_REQUEST, error.getBindingResult().getFieldErrors().stream()
                .map(field -> field.getField() + ": " + field.getDefaultMessage())
                .reduce((a, b) -> a + "; " + b).orElse("Invalid forecast alert"));
    }

    @ExceptionHandler(WeatherUnavailableException.class)
    public ResponseEntity<ProblemDetail> weatherUnavailable(WeatherUnavailableException error) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "The forecast is unavailable right now");
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatusCode status, String detail) {
        return ResponseEntity.status(status).body(ProblemDetail.forStatusAndDetail(status, detail));
    }
}
