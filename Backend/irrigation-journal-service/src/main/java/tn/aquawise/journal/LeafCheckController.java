package tn.aquawise.journal;

import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** Passes a leaf photo to the Python service and keeps the answer. A photo never changes a plan or a record. */
@RestController
@RequestMapping("/api/v1/leaf-checks")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "400", description = "INVALID_IMAGE, or a missing plotId or cropCode", content = @Content)
@ApiResponse(responseCode = "401", description = "Missing or invalid token", content = @Content)
@ApiResponse(responseCode = "403", description = "Wrong role, or the plot of another farmer", content = @Content)
@ApiResponse(responseCode = "404", description = "Plot not found", content = @Content)
@ApiResponse(responseCode = "503", description = "MS1 or the Python service is unavailable", content = @Content)
class LeafCheckController {
    private final PlotAccessService access;
    private final ObjectProvider<LeafClient> python;
    private final LeafCheckRepository checks;
    LeafCheckController(PlotAccessService access, ObjectProvider<LeafClient> python, LeafCheckRepository checks) {
        this.access = access; this.python = python; this.checks = checks;
    }

    @Operation(summary = "Measure the visible colours of a leaf photo, and optionally ask for an experimental suggestion",
            description = "laboratory=true also compares the photo with the known classes of tomato or bell pepper. "
                    + "The model did not pass the team's field test: its answer is a candidate, never a diagnosis.")
    @ApiResponse(responseCode = "201", description = "Colours measured and saved", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "413", description = "More than 5 MB or 16 megapixels", content = @Content)
    @ApiResponse(responseCode = "415", description = "Not a JPEG, PNG or WebP photo", content = @Content)
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    LeafCheck check(@RequestParam UUID plotId, @RequestParam String cropCode,
            @RequestParam(defaultValue = "false") boolean laboratory, @RequestPart("file") MultipartFile file) {
        if (cropCode.isBlank() || cropCode.length() > 40) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "cropCode is required.");
        FarmPlotClient.PlotAccess owner = access.check(plotId);
        Map<String, Object> answer;
        try {
            answer = python.getObject().screen(file);
        } catch (FeignException e) {
            throw switch (e.status()) {
                case 400 -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_IMAGE: this file is not a readable photo.");
                case 413 -> new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "The photo is too large: 5 MB and 16 megapixels at most.");
                case 415 -> new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only JPEG, PNG and WebP photos are accepted.");
                default -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The leaf service is unavailable. Your records still work.");
            };
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The leaf service is unavailable. Your records still work.");
        }
        var check = new LeafCheck();
        check.plotId = plotId;
        check.ownerSub = owner == null ? null : owner.ownerSub();
        check.cropCode = cropCode.trim();
        check.greenPercent = percent(answer.get("greenPercent"));
        check.yellowPercent = percent(answer.get("yellowPercent"));
        check.brownPercent = percent(answer.get("brownPercent"));
        check.message = String.valueOf(answer.get("message"));
        if (laboratory) addSuggestion(check, file);
        return checks.save(check);
    }

    /** The colours are already measured. If the model does not answer, the check is saved without a suggestion. */
    private void addSuggestion(LeafCheck check, MultipartFile file) {
        check.experimental = true;
        LeafClient.Suggestion suggestion;
        try {
            suggestion = python.getObject().suggest(check.cropCode, file);
        } catch (RuntimeException e) {
            check.status = "MODEL_UNAVAILABLE";
            return;
        }
        check.status = suggestion.status();
        check.reason = suggestion.reason();
        check.candidateLabel = suggestion.label();
        check.modelScore = suggestion.modelScore();
        check.alternatives = suggestion.alternatives();
        check.modelThreshold = suggestion.threshold();
        check.modelName = suggestion.modelName();
        check.modelVersion = suggestion.modelVersion();
    }

    @Operation(summary = "The last leaf checks of a plot")
    @ApiResponse(responseCode = "200", description = "Newest first, 20 at most", useReturnTypeSchema = true)
    @GetMapping
    List<LeafCheck> list(@RequestParam UUID plotId) {
        access.check(plotId);
        return checks.findTop20ByPlotIdOrderByCreatedAtDesc(plotId);
    }

    private static BigDecimal percent(Object value) { return value == null ? null : new BigDecimal(value.toString()); }
}
