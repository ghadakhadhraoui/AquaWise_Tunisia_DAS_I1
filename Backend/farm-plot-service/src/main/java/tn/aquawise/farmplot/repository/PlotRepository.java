package tn.aquawise.farmplot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.aquawise.farmplot.entity.Plot;

import java.util.List;
import java.util.UUID;

public interface PlotRepository extends JpaRepository<Plot, UUID> {

    List<Plot> findAllByFarm_PublicId(UUID farmId);
}