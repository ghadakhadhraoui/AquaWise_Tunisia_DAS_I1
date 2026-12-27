package tn.aquawise.waterbudget.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.waterbudget.dto.WaterSourceRequest;
import tn.aquawise.waterbudget.model.WaterSource;
import tn.aquawise.waterbudget.service.WaterSourceService;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/water-sources")
@Tag(name = "Water Sources", description = "Gestion des sources d'eau (MS5 - Water Budget)")
public class WaterSourceController {

    private final WaterSourceService service;

    public WaterSourceController(WaterSourceService service) {
        this.service = service;
    }

    @Operation(summary = "Lister les sources d'eau (filtre optionnel par region)")
    @GetMapping
    public List<WaterSource> getAll(@RequestParam(required = false) String region) {
        return region == null ? service.findAll() : service.findByRegion(region);
    }

    @Operation(summary = "Bilan global : capacite, niveau, taux de remplissage")
    @GetMapping("/summary")
    public Map<String, Object> summary() {
        return service.summary();
    }

    @Operation(summary = "Recuperer une source par id")
    @GetMapping("/{id}")
    public WaterSource getById(@PathVariable Long id) {
        return service.findById(id).orElseThrow(() -> notFound(id));
    }

    @Operation(summary = "Creer une source d'eau")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WaterSource create(@Valid @RequestBody WaterSourceRequest request) {
        return service.create(toEntity(request));
    }

    @Operation(summary = "Modifier une source d'eau")
    @PutMapping("/{id}")
    public WaterSource update(@PathVariable Long id, @Valid @RequestBody WaterSourceRequest request) {
        return service.update(id, toEntity(request)).orElseThrow(() -> notFound(id));
    }

    @Operation(summary = "Supprimer une source d'eau")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        if (!service.delete(id)) throw notFound(id);
    }

    private ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Source introuvable : " + id);
    }

    private WaterSource toEntity(WaterSourceRequest r) {
        WaterSource s = new WaterSource();
        s.setName(r.name());
        s.setType(r.type());
        s.setRegion(r.region());
        s.setCapacityM3(r.capacityM3());
        s.setCurrentLevelM3(r.currentLevelM3());
        return s;
    }
}
