package tn.aquawise.waterbudget.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import tn.aquawise.waterbudget.model.WaterSource;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WaterSourceRepository extends JpaRepository<WaterSource, Long> {
    List<WaterSource> findByOwnerSub(String ownerSub);
    List<WaterSource> findByOwnerSubAndRegion(String ownerSub, String region);
    Optional<WaterSource> findByFarmId(UUID farmId);

    /** Rows saved before the owner column existed go to the first farmer who lists the sources. */
    @Modifying
    @Query("UPDATE WaterSource s SET s.ownerSub = :owner WHERE s.ownerSub IS NULL")
    int claim(String owner);
}
