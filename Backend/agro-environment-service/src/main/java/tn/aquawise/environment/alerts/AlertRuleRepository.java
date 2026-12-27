package tn.aquawise.environment.alerts;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface AlertRuleRepository extends JpaRepository<AlertRule, UUID> {
    List<AlertRule> findByPlotIdOrderByCreatedAtDesc(UUID plotId);
    List<AlertRule> findByFarmIdOrderByCreatedAtDesc(UUID farmId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from AlertRule r where r.plotId = :plotId order by r.id")
    List<AlertRule> lockByPlot(@Param("plotId") UUID plotId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from AlertRule r where r.id = :id")
    Optional<AlertRule> lockById(@Param("id") UUID id);
}
