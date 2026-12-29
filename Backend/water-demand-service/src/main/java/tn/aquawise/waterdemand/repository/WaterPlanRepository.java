package tn.aquawise.waterdemand.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.aquawise.waterdemand.entity.WaterPlan;

import java.util.UUID;

public interface WaterPlanRepository extends JpaRepository<WaterPlan, UUID> {
}
