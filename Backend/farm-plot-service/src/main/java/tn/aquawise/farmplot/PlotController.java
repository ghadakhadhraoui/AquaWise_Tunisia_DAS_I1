package tn.aquawise.farmplot;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.farmplot.entity.Farm;
import tn.aquawise.farmplot.service.FarmService;

@Entity
class Plot {
    @Id @GeneratedValue(strategy = GenerationType.UUID) public UUID id;
    @ManyToOne(optional = false) Farm farm;
    public String name;
    public double areaM2;
}

interface PlotRepository extends JpaRepository<Plot, UUID> {
    List<Plot> findAllByFarmOwnerSub(String owner);
}

@RestController
class PlotController {
    private final PlotRepository plots;
    private final FarmService farms;
    PlotController(PlotRepository plots, FarmService farms) {
        this.plots = plots;
        this.farms = farms;
    }
    record CreatePlot(@NotNull Long farmId, @NotBlank @Size(max=100) String name, @Positive double areaM2) {}
    record Access(UUID plotId, UUID farmId, String ownerSub, boolean allowed, double areaM2) {}

    @PostMapping("/api/v1/plots")
    @ResponseStatus(HttpStatus.CREATED)
    Plot create(@Valid @RequestBody CreatePlot input) {
        Farm farm = farms.getFarmById(input.farmId());
        if (input.areaM2() / 10000 > farm.getAreaHectares())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Plot exceeds farm area");
        Plot plot = new Plot();
        plot.farm = farm;
        plot.name = input.name();
        plot.areaM2 = input.areaM2();
        return plots.save(plot);
    }

    @GetMapping("/api/v1/plots")
    List<Plot> mine(Principal caller) { return plots.findAllByFarmOwnerSub(caller.getName()); }

    @io.swagger.v3.oas.annotations.Hidden
    @GetMapping("/internal/plots/{id}/access")
    Access access(@PathVariable UUID id, Principal caller) {
        Plot plot = plots.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String owner = plot.farm.getOwnerSub();
        if (!caller.getName().equals(owner)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return new Access(id, plot.farm.getFarmUuid(), owner, true, plot.areaM2);
    }
}
