package tn.aquawise.journal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// Receives HTTP requests and lets Spring turn returned Java objects into JSON.
@io.swagger.v3.oas.annotations.OpenAPIDefinition(
        info = @io.swagger.v3.oas.annotations.info.Info(title = "AquaWise Irrigation Journal", version = "2.0"),
        servers = @io.swagger.v3.oas.annotations.servers.Server(url = "/ms6"))
@RestController
// Every path below starts with this shared API prefix.
@RequestMapping("/api/v1")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "Missing or invalid token", content = @Content)
@ApiResponse(responseCode = "403", description = "Wrong role (empty body) or plot access denied",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "404", description = "Record or plot not found",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "503", description = "Required service unavailable",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "400", description = "Invalid JSON, field, UUID or date range",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class IrrigationRecordController {
    private final IrrigationRecordService records;
    private final AnalyticsService analytics;

    // Spring supplies the two services; the controller does not access tables itself.
    public IrrigationRecordController(IrrigationRecordService records, AnalyticsService analytics) {
        this.records = records;
        this.analytics = analytics;
    }

    // GET reads a list. @RequestParam reads plotId, from and to from the query string.
    @GetMapping("/irrigation-records")
    @Operation(summary = "List records for one plot and an inclusive date range")
    @ApiResponse(responseCode = "200", description = "Records in date order")
    public List<IrrigationRecord> list(@RequestParam UUID plotId,
            @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return records.findRecords(plotId, from, to);
    }

    // @PathVariable reads the record ID from the URL; success returns 200 OK.
    @GetMapping("/irrigation-records/{id}")
    @Operation(summary = "Read one irrigation record")
    @ApiResponse(responseCode = "200", description = "Record found")
    @ApiResponse(responseCode = "404", description = "Record not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public IrrigationRecord get(@PathVariable UUID id) {
        return records.findRecord(id);
    }

    // @RequestBody reads JSON; @Valid checks constraints before the service is called.
    @PostMapping("/irrigation-records")
    @Operation(summary = "Create a record using volumeM3 or durationMin (optionally flowLps)")
    @ApiResponse(responseCode = "201", description = "Record created")
    public ResponseEntity<IrrigationRecord> create(@Valid @RequestBody IrrigationRecordRequest input) {
        IrrigationRecord record = records.create(input);
        // Return 201 Created and a Location header containing the new record's URL.
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}").buildAndExpand(record.getId()).toUri())
                .body(record);
    }

    // PUT replaces a record. Send all desired input fields, not just changed fields.
    @PutMapping("/irrigation-records/{id}")
    @Operation(summary = "Replace a record; send all desired input fields")
    @ApiResponse(responseCode = "200", description = "Record replaced")
    @ApiResponse(responseCode = "404", description = "Record not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public IrrigationRecord update(@PathVariable UUID id, @Valid @RequestBody IrrigationRecordRequest input) {
        return records.update(id, input);
    }

    // DELETE removes one record. 204 means success with no response body.
    @DeleteMapping("/irrigation-records/{id}")
    @Operation(summary = "Delete one irrigation record")
    @ApiResponse(responseCode = "204", description = "Record deleted", content = @Content)
    @ApiResponse(responseCode = "404", description = "Record not found",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        records.delete(id);
        return ResponseEntity.noContent().build();
    }

    // Read-only calculation: totals and comparisons are computed, not saved as rows.
    @GetMapping("/irrigation-analytics")
    @Operation(summary = "Total known water volume and daily plan comparisons")
    @ApiResponse(responseCode = "200", description = "Calculated totals and available plan comparisons")
    public AnalyticsResponse analytics(@RequestParam UUID plotId,
            @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return analytics.calculate(plotId, from, to);
    }
}
