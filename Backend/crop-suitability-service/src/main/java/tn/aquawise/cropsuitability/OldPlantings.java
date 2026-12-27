package tn.aquawise.cropsuitability;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Completes the plantings saved before the season rules: the newest one of each plot stays ACTIVE. */
@Component
class OldPlantings implements ApplicationRunner {
    private final PlantingRepository plantings;

    OldPlantings(PlantingRepository plantings) { this.plantings = plantings; }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        Set<UUID> done = new HashSet<>();
        for (Planting planting : plantings.findByPublicIdIsNull().stream()
                .sorted(Comparator.comparing((Planting old) -> old.plantedOn).thenComparing(old -> old.id).reversed()).toList()) {
            boolean newest = done.add(planting.plotId) && !plantings.existsByActivePlotId(planting.plotId);
            planting.publicId = UUID.randomUUID();
            planting.status = newest ? "ACTIVE" : "HARVESTED";
            planting.activePlotId = newest ? planting.plotId : null;
        }
    }
}
