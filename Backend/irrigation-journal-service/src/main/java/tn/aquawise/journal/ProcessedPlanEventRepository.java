package tn.aquawise.journal;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedPlanEventRepository extends JpaRepository<ProcessedPlanEvent, UUID> {
    boolean existsByPlanIdAndRevisionGreaterThan(UUID planId, int revision);
    boolean existsByPlanIdAndRevisionGreaterThanEqual(UUID planId, int revision);
}