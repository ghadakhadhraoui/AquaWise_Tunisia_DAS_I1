package tn.aquawise.environment.alerts;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.servers.Server;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.*;

@RestController
@Profile({"dev", "docker"})
@RequestMapping("/api/v1/environment")
public class AlertController {
    private final AlertService service;
    public AlertController(AlertService service) { this.service = service; }

    @PostMapping("/farms/{farmId}/conditions") @ResponseStatus(HttpStatus.CREATED) @Operation(tags = {"Weather conditions"}, servers = @Server(url = "/ms2"))
    public ResponseEntity<AlertRule> createCondition(@PathVariable UUID farmId, @Valid @RequestBody AlertService.ConditionRequest request) {
        AlertRule rule = service.createCondition(farmId, request);
        return ResponseEntity.created(URI.create("/api/v1/environment/farms/" + farmId + "/conditions/" + rule.id)).body(rule);
    }
    @GetMapping("/farms/{farmId}/conditions") @Operation(tags = {"Weather conditions"}, servers = @Server(url = "/ms2"))
    public List<AlertRule> conditions(@PathVariable UUID farmId) { return service.conditions(farmId); }
    @GetMapping("/farms/{farmId}/conditions/{id}") @Operation(tags = {"Weather conditions"}, servers = @Server(url = "/ms2"))
    public AlertRule condition(@PathVariable UUID farmId, @PathVariable UUID id) { return service.condition(farmId, id); }
    @PutMapping("/farms/{farmId}/conditions/{id}") @Operation(tags = {"Weather conditions"}, servers = @Server(url = "/ms2"))
    public AlertRule updateCondition(@PathVariable UUID farmId, @PathVariable UUID id, @Valid @RequestBody AlertService.ConditionRequest request) {
        return service.updateCondition(farmId, id, request);
    }
    @DeleteMapping("/farms/{farmId}/conditions/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @Operation(tags = {"Weather conditions"}, servers = @Server(url = "/ms2"))
    public void deleteCondition(@PathVariable UUID farmId, @PathVariable UUID id) { service.deleteCondition(farmId, id); }
    @PostMapping("/farms/{farmId}/evaluate") @Operation(tags = {"Environmental alerts"}, servers = @Server(url = "/ms2"))
    public AlertService.FarmEvaluation evaluateFarm(@PathVariable UUID farmId) { return service.evaluateFarm(farmId); }
    @GetMapping("/farms/{farmId}/alerts") @Operation(tags = {"Environmental alerts"}, servers = @Server(url = "/ms2"))
    public List<EnvironmentalAlert> farmAlerts(@PathVariable UUID farmId) { return service.farmAlerts(farmId); }

    @PostMapping("/alert-rules") @ResponseStatus(HttpStatus.CREATED) @Operation(tags = {"Plot alert rules (legacy)"}, servers = @Server(url = "/ms2"))
    public ResponseEntity<AlertRule> create(@Valid @RequestBody AlertService.RuleRequest request) {
        AlertRule rule = service.create(request);
        return ResponseEntity.created(URI.create("/api/v1/environment/alert-rules/" + rule.id)).body(rule);
    }
    @GetMapping("/alert-rules") @Operation(tags = {"Plot alert rules (legacy)"}, servers = @Server(url = "/ms2"))
    public List<AlertRule> rules(@RequestParam(required = false) UUID plotId) { return service.rules(plotId); }
    @GetMapping("/alert-rules/{id}") @Operation(tags = {"Plot alert rules (legacy)"}, servers = @Server(url = "/ms2"))
    public AlertRule rule(@PathVariable UUID id) { return service.rule(id); }
    @PutMapping("/alert-rules/{id}") @Operation(tags = {"Plot alert rules (legacy)"}, servers = @Server(url = "/ms2"))
    public AlertRule update(@PathVariable UUID id, @Valid @RequestBody AlertService.RuleRequest request) { return service.update(id, request); }
    @DeleteMapping("/alert-rules/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @Operation(tags = {"Plot alert rules (legacy)"}, servers = @Server(url = "/ms2"))
    public void delete(@PathVariable UUID id) { service.delete(id); }
    @PostMapping("/plots/{plotId}/evaluate") @Operation(tags = {"Environmental alerts"}, servers = @Server(url = "/ms2"))
    public AlertService.Evaluation evaluate(@PathVariable UUID plotId) { return service.evaluatePlot(plotId); }
    @GetMapping("/plots/{plotId}/alerts") @Operation(tags = {"Environmental alerts"}, servers = @Server(url = "/ms2"))
    public List<EnvironmentalAlert> alerts(@PathVariable UUID plotId, @RequestParam(required = false) EnvironmentalAlert.Status status) { return service.alerts(plotId, status); }
    @PatchMapping("/alerts/{id}/acknowledge") @Operation(tags = {"Environmental alerts"}, servers = @Server(url = "/ms2"))
    public EnvironmentalAlert acknowledge(@PathVariable UUID id) { return service.acknowledge(id); }
    @GetMapping("/notifications") @Operation(tags = {"Notifications"}, servers = @Server(url = "/ms2"))
    public List<Notification> notifications(@RequestParam(required = false) UUID plotId, @RequestParam(required = false) UUID farmId, @RequestParam(defaultValue = "false") boolean unread) {
        return farmId == null ? service.notifications(plotId, unread) : service.farmNotifications(farmId, unread);
    }
    @GetMapping("/notifications/unread-count") @Operation(tags = {"Notifications"}, servers = @Server(url = "/ms2"))
    public Map<String, Long> unreadCount(@RequestParam(required = false) UUID plotId, @RequestParam(required = false) UUID farmId) {
        return Map.of("count", farmId == null ? service.unreadCount(plotId) : service.farmUnreadCount(farmId));
    }
    @PatchMapping("/notifications/{id}/read") @Operation(tags = {"Notifications"}, servers = @Server(url = "/ms2"))
    public Notification read(@PathVariable UUID id) { return service.markRead(id); }
    @PatchMapping("/notifications/read-all") @ResponseStatus(HttpStatus.NO_CONTENT) @Operation(tags = {"Notifications"}, servers = @Server(url = "/ms2"))
    public void readAll(@RequestParam(required = false) UUID plotId, @RequestParam(required = false) UUID farmId) {
        if (farmId == null) service.markAllRead(plotId); else service.markFarmRead(farmId);
    }
    @DeleteMapping("/notifications/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @Operation(tags = {"Notifications"}, servers = @Server(url = "/ms2"))
    public void deleteNotification(@PathVariable UUID id) { service.deleteNotification(id); }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> applicationError(org.springframework.web.server.ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(
                ProblemDetail.forStatusAndDetail(error.getStatusCode(), Objects.requireNonNullElse(error.getReason(), "Request failed")));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail validation(MethodArgumentNotValidException error) {
        String message = error.getBindingResult().getFieldErrors().stream()
                .map(field -> field.getField() + ": " + field.getDefaultMessage()).reduce((a, b) -> a + "; " + b).orElse("Invalid rule");
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message);
    }
}
