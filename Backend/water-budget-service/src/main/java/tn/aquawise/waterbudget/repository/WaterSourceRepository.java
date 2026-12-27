package tn.aquawise.waterbudget.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.aquawise.waterbudget.model.WaterSource;
import java.util.List;

public interface WaterSourceRepository extends JpaRepository<WaterSource, Long> {
    List<WaterSource> findByRegion(String region);
}