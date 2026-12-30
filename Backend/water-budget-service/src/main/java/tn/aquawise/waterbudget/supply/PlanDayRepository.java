package tn.aquawise.waterbudget.supply;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.*;

public interface PlanDayRepository extends JpaRepository<PlanDayCopy, UUID> {
    List<PlanDayCopy> findByFarmIdAndOwnerSubAndDateGreaterThanEqualOrderByDateAscPlannedAtAscPlanIdAsc(UUID farmId, String ownerSub, LocalDate from);
    List<PlanDayCopy> findByOwnerSubOrderByDateDesc(String ownerSub);
    boolean existsByPlanIdAndRevisionGreaterThanEqual(UUID planId, int revision);
    boolean existsByPlanIdAndRevisionGreaterThan(UUID planId, int revision);
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM PlanDayCopy p WHERE p.planId = :planId")
    void deletePlan(UUID planId);
}
