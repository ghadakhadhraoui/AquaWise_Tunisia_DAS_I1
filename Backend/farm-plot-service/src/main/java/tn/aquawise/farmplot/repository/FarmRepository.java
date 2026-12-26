package tn.aquawise.farmplot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.aquawise.farmplot.entity.Farm;

import java.util.Optional;
import java.util.UUID;

public interface FarmRepository extends JpaRepository<Farm, Long> {

    Optional<Farm> findByPublicId(UUID publicId);
}