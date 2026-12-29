package tn.aquawise.farmplot;

import java.nio.file.*;
import java.security.MessageDigest;
import java.util.UUID;
import static java.nio.charset.StandardCharsets.UTF_8;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tn.aquawise.farmplot.service.PlotService;
import tn.aquawise.farmplot.dto.PlotResponse;

/** MS1 rotates a private key on startup. Only MS2 can read its shared volume. */
@RestController
@io.swagger.v3.oas.annotations.Hidden
@ConditionalOnProperty(name="monitoring.key.path")
class MonitoringAccess {
    private final PlotService plots;
    private final String key = UUID.randomUUID().toString() + UUID.randomUUID();

    MonitoringAccess(PlotService plots, org.springframework.core.env.Environment env) throws java.io.IOException {
        this.plots = plots;
        Files.writeString(Path.of(env.getRequiredProperty("monitoring.key.path")), key);
    }

    @GetMapping("/internal/monitoring/{id}")
    PlotResponse check(@PathVariable UUID id, @RequestHeader("X-Monitor-Key") String credential,
                       @RequestHeader("X-Plot-Owner") String owner) {
        if (!MessageDigest.isEqual(key.getBytes(UTF_8), credential.getBytes(UTF_8)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return plots.getPlotById(id, owner);
    }
}
