package tn.aquawise.journal;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// Reads MS6's own plan copies. It never queries MS4's database.
public interface PlanDayCopyRepository extends JpaRepository<PlanDayCopy, UUID> {
    java.util.Optional<PlanDayCopy> findByPlotIdAndDate(UUID plotId, LocalDate date);
    List<PlanDayCopy> findByPlanId(UUID planId);
    // Read this plot's locally stored plan days within an inclusive date range.
    List<PlanDayCopy> findByPlotIdAndDateBetweenOrderByDateAsc(
            UUID plotId, LocalDate from, LocalDate to);
}
