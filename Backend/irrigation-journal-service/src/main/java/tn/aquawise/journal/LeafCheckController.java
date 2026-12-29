package tn.aquawise.journal;

import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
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
class LeafCheckController {
    private final PlotAccessService access;
    private final ObjectProvider<LeafClient> python;
    private final LeafCheckRepository checks;
    LeafCheckController(PlotAccessService access, ObjectProvider<LeafClient> python, LeafCheckRepository checks) {
        this.access = access; this.python = python; this.checks = checks;
    }

    @Operation(summary = "Measure colours or opt into the laboratory model demonstration.")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    LeafCheck check(@RequestParam UUID plotId, @RequestParam String cropCode, @RequestParam(defaultValue="false") boolean laboratory, @RequestPart("file") MultipartFile file) {
        if (cropCode.isBlank() || cropCode.length() > 40) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "cropCode is required.");
        FarmPlotClient.PlotAccess owner = access.check(plotId);
        Map<String, Object> answer;
        try {
            answer = laboratory ? python.getObject().lab(cropCode.trim(),file) : python.getObject().screen(file);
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
        if (laboratory) {
            check.status = String.valueOf(answer.get("status"));
            check.modelName = String.valueOf(answer.get("modelName"));
            check.modelVersion = String.valueOf(answer.get("modelVersion"));
            check.candidateLabel = (String) answer.get("label");
            check.confidence = percent(answer.get("confidence"));
        }
        return checks.save(check);
    }

    @Operation(summary = "The last leaf checks of a plot")
    @GetMapping
    List<LeafCheck> list(@RequestParam UUID plotId) {
        access.check(plotId);
        return checks.findTop20ByPlotIdOrderByCreatedAtDesc(plotId);
    }

    private static BigDecimal percent(Object value) { return value == null ? null : new BigDecimal(value.toString()); }
}
