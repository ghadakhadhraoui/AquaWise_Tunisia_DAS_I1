package tn.aquawise.environment.alerts;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface EnvironmentalAlertRepository extends JpaRepository<EnvironmentalAlert, UUID> {
    Optional<EnvironmentalAlert> findByActiveRuleId(UUID ruleId);
    List<EnvironmentalAlert> findByRuleId(UUID ruleId);
    List<EnvironmentalAlert> findByPlotIdOrderByTriggeredAtDesc(UUID plotId);
}
