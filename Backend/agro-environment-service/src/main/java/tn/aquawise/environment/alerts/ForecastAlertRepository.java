package tn.aquawise.environment.alerts;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface ForecastAlertRepository extends JpaRepository<ForecastAlert, UUID> {
    List<ForecastAlert> findByFarmIdAndOwnerSubOrderByCreatedAtDesc(UUID farmId, String ownerSub);
    @Query("select distinct a.farmId from ForecastAlert a where a.enabled = true")
    List<UUID> farmsWithEnabledAlerts();
    interface Target { UUID getFarmId(); String getOwnerSub(); }
    @Query("select distinct a.farmId as farmId, a.ownerSub as ownerSub from ForecastAlert a where a.enabled=true")
    List<Target> enabledTargets();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from ForecastAlert a where a.farmId = :farmId order by a.id")
    List<ForecastAlert> lockByFarm(@Param("farmId") UUID farmId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from ForecastAlert a where a.id = :id")
    Optional<ForecastAlert> lockById(@Param("id") UUID id);
}
