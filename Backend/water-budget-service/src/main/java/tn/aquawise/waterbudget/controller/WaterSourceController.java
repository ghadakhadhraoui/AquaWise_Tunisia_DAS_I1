package tn.aquawise.waterbudget.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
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

    @Operation(summary = "Lister toutes les sources d'eau (filtre optionnel par region)")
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
    public ResponseEntity<WaterSource> getById(@PathVariable Long id) {
        return service.findById(id).map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "Creer une source d'eau")
    @PostMapping
    public WaterSource create(@RequestBody WaterSource source) {
        return service.create(source);
    }

    @Operation(summary = "Modifier une source d'eau")
    @PutMapping("/{id}")
    public ResponseEntity<WaterSource> update(@PathVariable Long id, @RequestBody WaterSource source) {
        return service.update(id, source).map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "Supprimer une source d'eau")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        return service.delete(id) ? ResponseEntity.noContent().build()
                                  : ResponseEntity.notFound().build();
    }
}