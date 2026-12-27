package tn.aquawise.waterbudget.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.waterbudget.dto.WaterSourceRequest;
import tn.aquawise.waterbudget.model.WaterSource;
import tn.aquawise.waterbudget.service.WaterSourceService;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/water-sources", "/api/v1/water-sources"})
@Tag(name = "Water Sources", description = "Gestion des sources d'eau (MS5 - Water Budget)")
public class WaterSourceController {

    private final WaterSourceService service;

    public WaterSourceController(WaterSourceService service) {
        this.service = service;
    }

    @Operation(summary = "Lister les sources d'eau (filtre optionnel par region)")
    @GetMapping
    public List<WaterSource> getAll(@RequestParam(required = false) String region, Principal caller) {
        return region == null ? service.findAll(caller.getName()) : service.findByRegion(caller.getName(), region);
    }

    @Operation(summary = "Bilan global : capacite, niveau, taux de remplissage")
    @GetMapping("/summary")
    public Map<String, Object> summary(Principal caller) {
        return service.summary(caller.getName());
    }

    @Operation(summary = "Recuperer une source par id")
    @GetMapping("/{id}")
    public WaterSource getById(@PathVariable Long id, Principal caller) {
        return service.findById(caller.getName(), id).orElseThrow(() -> notFound(id));
    }

    @Operation(summary = "Creer une source d'eau")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WaterSource create(@Valid @RequestBody WaterSourceRequest request, Principal caller,
                              @Parameter(hidden = true) @RequestHeader("Authorization") String token) {
        return service.create(caller.getName(), token, toEntity(request), level(request));
    }

    @Operation(summary = "Modifier une source d'eau")
    @PutMapping("/{id}")
    public WaterSource update(@PathVariable Long id, @Valid @RequestBody WaterSourceRequest request, Principal caller,
                              @Parameter(hidden = true) @RequestHeader("Authorization") String token) {
        return service.update(caller.getName(), token, id, toEntity(request), level(request)).orElseThrow(() -> notFound(id));
    }

    @Operation(summary = "Supprimer une source d'eau")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Principal caller) {
        if (!service.delete(caller.getName(), id)) throw notFound(id);
    }

    private ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Source introuvable : " + id);
    }

    private static BigDecimal level(WaterSourceRequest request) {
        return request.currentLevelM3() == null ? null : BigDecimal.valueOf(request.currentLevelM3());
    }

    private WaterSource toEntity(WaterSourceRequest r) {
        WaterSource s = new WaterSource();
        s.setName(r.name());
        s.setType(r.type());
        s.setRegion(r.region());
        s.setCapacityM3(r.capacityM3());
        s.setCurrentLevelM3(r.currentLevelM3());
        s.setFarmId(r.farmId());
        s.setHasStorage(r.storage());
        s.setFlowLps(r.flowLps());
        return s;
    }
}
